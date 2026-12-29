package app.taskcalendar

import android.content.Context
import android.net.ConnectivityManager
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import app.taskcalendar.core.Action
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.data.Repository
import app.taskcalendar.sync.SyncClient
import app.taskcalendar.sync.SyncResult
import app.taskcalendar.sync.SyncSettings
import app.taskcalendar.sync.SyncWorker
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertTrue

/** A network takes this long at most to come or go. */
private const val NETWORK_MILLIS = 60_000L

/** The background sync runs within this time of the network returning. */
private const val UPLOAD_MILLIS = 120_000L

private const val PROBE_MILLIS = 2_000

/** Runs against a real server started on the machine that hosts the emulator. */
@RunWith(AndroidJUnit4::class)
class SyncTest {
    @get:Rule
    val localNetwork = localNetworkPermission()

    private val arguments = InstrumentationRegistry.getArguments()
    private val url by lazy {
        requireNotNull(arguments.getString("serverUrl")) { "No serverUrl argument" }
    }
    private val password = arguments.getString("serverPassword") ?: "test-password"
    private val today = LocalDate.now()

    /** A second device: its own database and settings, the same app code. */
    private class Phone {
        private val name = "phone-${UUID.randomUUID()}"
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val settings = SyncSettings(context, name)
        val repository = Repository(database)
        val client = SyncClient(database, settings)

        fun data() = runBlocking { repository.snapshot() }

        fun sync() = runBlocking { client.sync() }

        fun close() {
            database.close()
            context.deleteSharedPreferences(name)
        }
    }

    private val phones = mutableListOf<Phone>()

    private fun phone(): Phone =
        Phone().also {
            phones += it
            assertEquals(null, runBlocking { it.client.signIn(url, password) })
            assertEquals(SyncResult.Done, it.sync())
        }

    @Before
    fun clean() {
        assertNotNull("Pass -e serverUrl to run the sync tests", url)
        reset()
        network(true)
    }

    @After
    fun restore() {
        network(true)
        phones.forEach { it.close() }
    }

    private fun assertHoldsTheLaterTick(
        device: Phone,
        id: String,
    ) {
        val record = device.data().recordsFor(id).single()
        assertEquals("second", record.remark)
        assertEquals(Action.SKIPPED, record.action)
    }

    private fun network(on: Boolean) {
        val state = if (on) "enable" else "disable"
        val _ = shell("svc wifi $state")
        val _ = shell("svc data $state")
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        waitFor("network $state", NETWORK_MILLIS) {
            Unit.takeIf { (manager.activeNetwork != null) == on }
        }
        // A network can be listed before it carries traffic.
        if (on) waitFor("the test server", NETWORK_MILLIS) { Unit.takeIf { serverAnswers() } }
    }

    private fun serverAnswers(): Boolean =
        runCatching {
            val connection = URL("$url/api/session").openConnection() as HttpURLConnection
            connection.connectTimeout = PROBE_MILLIS
            connection.readTimeout = PROBE_MILLIS
            connection.responseCode
            connection.disconnect()
        }.isSuccess

    @Test
    fun offlineTicksOnTwoPhonesBecomeOneRecord() {
        val first = phone()
        val title = "Shared ${UUID.randomUUID()}"
        val id = runBlocking { first.repository.create(draft(title, date = today)) }
        assertEquals(SyncResult.Done, first.sync())
        val second = phone()
        assertEquals(title, second.data().entry(id)?.title)

        network(false)
        runBlocking {
            assertTrue(first.repository.record(id, today, Action.DONE, today, "first"))
            // The second tick has to be the later one.
            val ticked = System.currentTimeMillis()
            waitFor("a later time") { Unit.takeIf { System.currentTimeMillis() > ticked } }
            assertTrue(second.repository.record(id, today, Action.SKIPPED, today, "second"))
        }
        assertTrue(first.sync() is SyncResult.Failed)
        assertEquals(
            "first",
            first
                .data()
                .recordsFor(id)
                .single()
                .remark,
        )

        network(true)
        assertEquals(SyncResult.Done, first.sync())
        assertEquals(SyncResult.Done, second.sync())
        assertEquals(SyncResult.Done, first.sync())

        // The later tick wins everywhere, and there is one record.
        assertHoldsTheLaterTick(first, id)
        assertHoldsTheLaterTick(second, id)
        assertHoldsTheLaterTick(phone(), id)
    }

    @Test
    fun editsAndDeletionsReachTheOtherPhone() {
        val first = phone()
        val id = runBlocking { first.repository.create(draft("Before", date = today)) }
        val _ = first.sync()
        val second = phone()
        runBlocking { second.repository.update(id, draft("After", date = today)) }
        val _ = second.sync()
        val _ = first.sync()
        assertEquals("After", first.data().entry(id)?.title)
        runBlocking { first.repository.delete(id) }
        val _ = first.sync()
        val _ = second.sync()
        assertEquals(null, second.data().entry(id))
    }

    @Test
    fun theBackgroundSyncIsScheduledOnlyWhileSignedIn() {
        fun scheduled() =
            WorkManager
                .getInstance(context)
                .getWorkInfosForUniqueWork(SyncWorker.PERIODIC)
                .get()
                .any { !it.state.isFinished }

        waitFor("no periodic sync while signed out") { Unit.takeIf { !scheduled() } }
        assertEquals(null, runBlocking { syncFeature.client.signIn(url, password) })
        waitFor("the periodic sync") { Unit.takeIf { scheduled() } }
        runBlocking { syncFeature.client.signOut() }
        waitFor("no periodic sync after signing out") { Unit.takeIf { !scheduled() } }
    }

    @Test
    fun aChangeMadeOfflineIsSentWhenTheNetworkReturns() {
        // Uses the app's own repository, so the background worker does the sending.
        assertEquals(null, runBlocking { syncFeature.client.signIn(url, password) })
        runBlocking { container.sync() }
        network(false)
        val title = "Offline ${UUID.randomUUID()}"
        val id = runBlocking { container.repository.create(draft(title, date = today)) }
        network(true)

        val other = phone()
        val _ =
            waitFor("the background upload", UPLOAD_MILLIS) {
                val _ = other.sync()
                other.data().entry(id)
            }
        assertEquals(title, other.data().entry(id)?.title)
    }
}

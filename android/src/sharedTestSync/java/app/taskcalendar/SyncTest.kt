package app.taskcalendar

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertTrue

/** The background sync runs within this time of the network returning. */
private const val UPLOAD_MILLIS = 120_000L

/** Runs against a real server, on the machine that hosts the emulator or in the unit test. */
@RunWith(AndroidJUnit4::class)
class SyncTest {
    @get:Rule
    val localNetwork = localNetworkPermission()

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
            assertEquals(null, runBlocking { it.client.signIn(testServerUrl, testServerPassword) })
            assertEquals(SyncResult.Done, it.sync())
        }

    @Before
    fun clean() {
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
        assertEquals(
            null,
            runBlocking { syncFeature.client.signIn(testServerUrl, testServerPassword) },
        )
        waitFor("the periodic sync") { Unit.takeIf { scheduled() } }
        runBlocking { syncFeature.client.signOut() }
        waitFor("no periodic sync after signing out") { Unit.takeIf { !scheduled() } }
    }

    @Test
    fun aChangeMadeOfflineIsSentWhenTheNetworkReturns() {
        // Uses the app's own repository, so the background worker does the sending.
        assertEquals(
            null,
            runBlocking { syncFeature.client.signIn(testServerUrl, testServerPassword) },
        )
        runBlocking { container.sync() }
        network(false)
        val title = "Offline ${UUID.randomUUID()}"
        val id = runBlocking { container.repository.create(draft(title, date = today)) }
        network(true)

        val other = phone()
        val _ =
            waitFor("the background upload", UPLOAD_MILLIS) {
                runBackgroundWork()
                val _ = other.sync()
                other.data().entry(id)
            }
        assertEquals(title, other.data().entry(id)?.title)
    }
}

package app.taskcalendar

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.data.Documents
import app.taskcalendar.ui.AppViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val CLOSED = "app.taskcalendar.closed"

/** What the stored data, the files and the notifications refuse or leave alone. */
@RunWith(AndroidJUnit4::class)
class RefusalsTest {
    @get:Rule
    val permission = notificationPermission()

    private val today = LocalDate.now()
    private val repository get() = container.repository

    @Before
    fun empty() = reset()

    private fun create(): String = runBlocking { repository.create(draft("Water plants")) }

    private fun tick(
        id: String,
        date: LocalDate = today,
    ): Boolean = runBlocking { repository.record(id, date, Action.DONE, today, "") }

    @Test
    fun aTickOfAnOccurrenceThatIsNotDueIsRefused() {
        val id = create()
        assertFalse(tick(id, today.plusDays(1)))
        assertFalse(tick("missing"))
        runBlocking { val _ = repository.delete(id) }
        assertFalse(tick(id))
    }

    @Test
    fun aRecordIsUndoneOnce() {
        val id = create()
        assertEquals(true, tick(id))
        assertEquals(true, runBlocking { repository.undo(id, today) })
        assertEquals(false, runBlocking { repository.undo(id, today) })
    }

    @Test
    fun onlyATickThatIsTakenIsAnnounced() {
        val id = create()
        val model = AppViewModel(container.services())
        model.tick(id, today.plusDays(1), Action.DONE)
        model.tick(id, today, Action.DONE)
        val announced = waitFor("the announcement") { model.ticked.value }
        assertEquals(today, announced.date)
    }

    @Test
    fun aDocumentThatGivesNoStreamIsReported() {
        val _ = Robolectric.setupContentProvider(ClosedProvider::class.java, CLOSED)
        val documents = Documents(context.contentResolver)
        val silent = "content://$CLOSED/silent".toUri()
        assertNull(runBlocking { documents.read(silent) })
        assertFalse(runBlocking { documents.write(silent, "text") })
    }

    @Test
    fun aNotificationThatIsNotOfAnItemStays() {
        val manager = context.getSystemService(NotificationManager::class.java)
        val other =
            Notification.Builder(context, "due").setSmallIcon(R.drawable.ic_notification).build()
        manager.notify("other", 1, other)
        runBlocking { container.scheduler.refresh() }
        assertNotNull(manager.activeNotifications.find { it.tag == "other" })
    }

    private fun send(intent: Intent) {
        context.sendBroadcast(intent.setClass(context, DebugReceiver::class.java))
        shadowOf(context.mainLooper).idle()
    }

    @Test
    fun theDebugReceiverNeedsATitleAndAType() {
        send(Intent("app.taskcalendar.SEED").putExtra("type", EntryType.TASK.name))
        send(Intent("app.taskcalendar.SEED").putExtra("title", "Seeded"))
        send(Intent("app.taskcalendar.SEED").putExtra("title", "Kept").putExtra("type", "TASK"))
        val _ = waitFor("the whole request") { data().entries.singleOrNull() }
        assertEquals("Kept", data().entries.single().title)
        val id = data().entries.single().id
        assertEquals(true, tick(id))
        awaitDump("dumped 1 entries")
        runBlocking { val _ = repository.delete(id) }
        awaitDump("dumped 0 entries")
    }

    /** Asks for the history and waits until the whole of it has been written to the log. */
    private fun awaitDump(end: String) {
        send(Intent("app.taskcalendar.DUMP"))
        val written =
            waitFor(end) { ShadowLog.getLogsForTag("TaskCalendarDebug").find { it.msg == end } }
        assertEquals(end, written.msg)
    }
}

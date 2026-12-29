package app.taskcalendar

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.Alert
import app.taskcalendar.core.EntryType
import app.taskcalendar.notify.ActionReceiver
import app.taskcalendar.notify.AlarmReceiver
import app.taskcalendar.notify.Notifications
import app.taskcalendar.notify.SystemEventReceiver
import app.taskcalendar.ui.shortDate
import app.taskcalendar.ui.shortTime
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val SOON_SECONDS = 2L

/** The notifications of what is due, their buttons and the events that bring them back. */
@RunWith(AndroidJUnit4::class)
class NotificationsTest {
    @get:Rule
    val permission = notificationPermission()

    private val today = LocalDate.now()
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    @Before
    fun empty() {
        reset()
        Notifications.createChannel(context)
    }

    private fun refresh() = runBlocking { container.scheduler.refresh() }

    /** Stores a draft that comes due shortly, and waits for its notification. */
    private fun post(
        title: String,
        type: EntryType = EntryType.TASK,
    ) {
        runBlocking { val _ = container.repository.create(dueSoon(title, type, SOON_SECONDS)) }
        val _ =
            waitFor("the notification of $title") {
                refresh()
                notification(title)
            }
    }

    private fun alert(
        type: EntryType,
        date: LocalDate,
        start: LocalTime? = null,
    ) = Alert("e1", "$type $date ${start?.toString().orEmpty()}", type, date, LocalTime.NOON, start)

    private fun textOf(alert: Alert): String {
        Notifications.post(context, alert, today)
        return notification(alert.title)
            ?.notification
            ?.extras
            ?.getString("android.text")
            .orEmpty()
    }

    private fun send(intent: Intent) {
        context.sendBroadcast(intent)
        shadowOf(context.mainLooper).idle()
    }

    @Test
    fun aNotificationSaysWhenItsItemIsDue() {
        val past = today.minusDays(2)
        assertEquals("Overdue since ${shortDate(past)}", textOf(alert(EntryType.TASK, past)))
        assertEquals("Missed on ${shortDate(past)}", textOf(alert(EntryType.EVENT, past)))
        assertEquals("Due today", textOf(alert(EntryType.TASK, today)))
        assertEquals("Today", textOf(alert(EntryType.EVENT, today)))
        val start = LocalTime.of(15, 0)
        assertEquals(shortTime(start), textOf(alert(EntryType.EVENT, today, start)))
    }

    @Test
    fun onlyATaskCanBeSettledFromItsNotification() {
        post("Water plants")
        post("Party", EntryType.EVENT)
        assertEquals(
            listOf("Done", "Skip"),
            notification("Water plants")?.notification?.actions?.map { it.title },
        )
        assertTrue(notification("Party")?.notification?.actions.isNullOrEmpty())
    }

    @Test
    fun theDoneButtonRecordsTheTaskAndRemovesItsNotification() {
        post("Water plants")
        val done = assertNotNull(notification("Water plants")?.notification?.actions?.first())
        done.actionIntent.send()
        shadowOf(context.mainLooper).idle()
        val _ = waitFor("the record") { data().records.singleOrNull { it.action == Action.DONE } }
        waitFor("the removal") { Unit.takeIf { notification("Water plants") == null } }
    }

    @Test
    fun anIncompleteButtonDoesNothing() {
        val complete =
            Intent(context, ActionReceiver::class.java)
                .putExtra(ActionReceiver.EXTRA_ENTRY, "e1")
                .putExtra(ActionReceiver.EXTRA_DATE, today.toString())
                .putExtra(ActionReceiver.EXTRA_ACTION, Action.DONE.name)
        send(Intent(context, ActionReceiver::class.java))
        send(Intent(complete).apply { removeExtra(ActionReceiver.EXTRA_DATE) })
        send(Intent(complete).apply { removeExtra(ActionReceiver.EXTRA_ACTION) })
        send(complete)
        assertTrue(data().records.isEmpty())
    }

    @Test
    fun aRestartSetsTheAlarmAgain() {
        val alarms = context.getSystemService(AlarmManager::class.java)
        // The start of the app sets the first alarm, which is then taken away.
        val _ = waitFor("the first alarm") { shadowOf(alarms).peekNextScheduledAlarm() }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val due = Intent(context, AlarmReceiver::class.java)
        alarms.cancel(PendingIntent.getBroadcast(context, 0, due, flags))
        send(Intent(context, SystemEventReceiver::class.java).setAction("app.taskcalendar.OTHER"))
        assertNull(shadowOf(alarms).peekNextScheduledAlarm())
        val restarted = Intent(context, SystemEventReceiver::class.java)
        send(restarted.setAction(Intent.ACTION_BOOT_COMPLETED))
        val _ = waitFor("the alarm") { shadowOf(alarms).peekNextScheduledAlarm() }
    }

    @Test
    fun anAlarmShowsWhatHasComeDue() {
        runBlocking {
            val due = dueSoon("Water plants", EntryType.TASK, SOON_SECONDS)
            val _ = container.repository.create(due)
        }
        val _ =
            waitFor("the notification") {
                send(Intent(context, AlarmReceiver::class.java))
                notification("Water plants")
            }
    }

    @Test
    fun aDeletedItemLosesItsNotification() {
        post("Water plants")
        val id = data().entries.single().id
        runBlocking { val _ = container.repository.delete(id) }
        waitFor("the removal") { Unit.takeIf { notification("Water plants") == null } }
    }

    @Test
    fun aBlockedNotificationAppearsOnceAllowed() {
        shadowOf(manager).setNotificationsEnabled(false)
        runBlocking {
            val _ =
                container.repository.create(dueSoon("Water plants", EntryType.TASK, SOON_SECONDS))
        }
        waitFor("the time") {
            refresh().let { Unit.takeIf { container.settings.expectedAlerts.isNotEmpty() } }
        }
        assertFalse(Notifications.enabled(context))
        shadowOf(manager).setNotificationsEnabled(true)
        val _ = waitFor("the notification") { refresh().let { notification("Water plants") } }
    }

    /** Android 12 lets a person take the permission for exact alarms back. */
    @Test
    @Config(sdk = [31])
    fun theAlarmIsExactOnlyWhileExactAlarmsAreAllowed() {
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        refresh()
        assertEquals(0L, assertNotNull(alarms.peekNextScheduledAlarm()).windowLengthMs)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        refresh()
        assertNotEquals(0L, assertNotNull(alarms.peekNextScheduledAlarm()).windowLengthMs)
    }

    @Test
    fun theDebugReceiverAddsAnEntryAndWritesTheHistory() {
        send(
            Intent("app.taskcalendar.SEED")
                .setClass(context, DebugReceiver::class.java)
                .putExtra("title", "Seeded")
                .putExtra("type", EntryType.TASK.name),
        )
        val entry =
            waitFor("the seeded entry") { data().entries.singleOrNull { it.title == "Seeded" } }
        runBlocking {
            val _ = container.repository.record(entry.id, entry.date, Action.DONE, today, "")
        }
        send(Intent("app.taskcalendar.DUMP").setClass(context, DebugReceiver::class.java))
        send(Intent("app.taskcalendar.OTHER").setClass(context, DebugReceiver::class.java))
        assertEquals(1, data().entries.size)
    }
}

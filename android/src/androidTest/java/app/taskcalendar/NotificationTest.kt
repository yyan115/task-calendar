package app.taskcalendar

import android.app.Notification
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.pendingDue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class NotificationTest {
    @get:Rule
    val permission: TestRule = notificationPermission()

    @Before
    fun clean() {
        reset()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressHome()
    }

    private fun data() = runBlocking { container.repository.snapshot() }

    private fun tapAndAwaitRecord(
        title: String,
        label: String,
    ): Pair<String, app.taskcalendar.core.Record> {
        val id = runBlocking { container.repository.create(dueSoon(title, EntryType.TASK)) }
        // The alarm shows the notification. Nothing else asks for it.
        val shown = waitFor("notification") { notification(title) }
        val actions = shown.notification.actions
        assertEquals(listOf("Done", "Skip"), actions.map { it.title.toString() })
        actions.first { it.title.toString() == label }.actionIntent.send()
        val record = waitFor("history record") { data().recordsFor(id).singleOrNull() }
        waitFor("notification removed") { Unit.takeIf { notification(title) == null } }
        return id to record
    }

    @Test
    fun notificationsFollowTheGuidelines() {
        val _ =
            runBlocking {
                container.repository.create(dueSoon("Water plants", EntryType.TASK))
            }
        val shown = waitFor("notification") { notification("Water plants") }.notification
        val channel =
            context
                .getSystemService(NotificationManager::class.java)
                .getNotificationChannel(shown.channelId)
        assertEquals(context.getString(R.string.channel_reminders), channel.name.toString())
        assertEquals(Notification.CATEGORY_REMINDER, shown.category)
        assertNotNull(shown.smallIcon)
        assertNotNull(shown.contentIntent)
        assertNotNull(shown.extras.getCharSequence(Notification.EXTRA_TEXT))
        // A tap removes it, and it can be swiped away.
        val shape = Notification.FLAG_AUTO_CANCEL or Notification.FLAG_ONGOING_EVENT
        assertEquals(Notification.FLAG_AUTO_CANCEL, shown.flags and shape)
    }

    @Test
    fun taskNotificationDoneRecordsWithoutOpeningTheApp() {
        val (id, record) = tapAndAwaitRecord("Done from shade", "Done")
        assertEquals(Action.DONE, record.action)
        val snapshot = data()
        assertEquals(
            LocalDate.now().plusWeeks(1),
            pendingDue(snapshot.entry(id)!!, snapshot.recordsFor(id)),
        )
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertNotEquals(context.packageName, device.currentPackageName)
    }

    @Test
    fun taskNotificationSkipRecordsASkip() {
        val (_, record) = tapAndAwaitRecord("Skip from shade", "Skip")
        assertEquals(Action.SKIPPED, record.action)
    }

    @Test
    fun eventNotificationHasNoButtons() {
        runBlocking { container.repository.create(dueSoon("Only an event", EntryType.EVENT)) }
        val shown = waitFor("notification") { notification("Only an event") }
        assertEquals(0, shown.notification.actions?.size ?: 0)
    }

    @Test
    fun tickingInTheAppRemovesTheNotification() {
        val id =
            runBlocking { container.repository.create(dueSoon("Ticked in app", EntryType.TASK)) }
        val _ = waitFor("notification") { notification("Ticked in app") }
        runBlocking {
            container.repository.record(id, LocalDate.now(), Action.DONE, LocalDate.now(), "")
        }
        waitFor("notification removed") { Unit.takeIf { notification("Ticked in app") == null } }
    }

    @Test
    fun aShownNotificationIsNotRepeated() {
        runBlocking { container.repository.create(dueSoon("Once only", EntryType.TASK)) }
        val _ = waitFor("notification") { notification("Once only") }
        context.getSystemService(android.app.NotificationManager::class.java).cancelAll()
        waitFor("cancel") { Unit.takeIf { notification("Once only") == null } }
        // Planning runs again for a later entry, whose notification shows that posting has
        // happened.
        runBlocking {
            container.scheduler.refresh()
            val _ = container.repository.create(dueSoon("Later", EntryType.TASK))
        }
        val _ = waitFor("the later notification") { notification("Later") }
        assertEquals(null, notification("Once only"))
    }
}

package app.taskcalendar

import android.app.NotificationManager
import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.data.CalendarView
import app.taskcalendar.data.Formats
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalDateTime

val context: Context get() = ApplicationProvider.getApplicationContext()

val container: AppContainer get() = context.app

val weekly = Repeat(RepeatUnit.WEEK, 1)

fun draft(
    title: String,
    type: EntryType = EntryType.TASK,
    date: LocalDate = LocalDate.now(),
    repeat: Repeat? = weekly,
) = EntryDraft(title = title, type = type, date = date, repeat = repeat)

/** A draft whose notification is due a few seconds from now. */
fun dueSoon(
    title: String,
    type: EntryType,
    seconds: Long = 6,
): EntryDraft {
    val at = LocalDateTime.now().plusSeconds(seconds).withNano(0)
    return draft(title, type, at.toLocalDate()).copy(alertTime = at.toLocalTime())
}

/**
 * Removes all data, notifications and the server connection left by an earlier test. The page that asks
 * for permissions counts as dealt with unless [onboarded] is false.
 */
fun reset(onboarded: Boolean = true) =
    runBlocking {
        container.settings.markPermissionsShown(onboarded)
        container.settings.setFormats(Formats())
        container.settings.calendarView = CalendarView.MONTH
        container.server.signOut()
        container.database.clearAllTables()
        context.getSystemService(NotificationManager::class.java).cancelAll()
    }

fun shell(command: String): String {
    val output =
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }
}

fun <T : Any> waitFor(
    what: String,
    timeoutMs: Long = 45_000,
    probe: () -> T?,
): T {
    val end = SystemClock.elapsedRealtime() + timeoutMs
    while (true) {
        probe()?.let { return it }
        check(SystemClock.elapsedRealtime() < end) { "Timed out waiting for $what" }
        SystemClock.sleep(250)
    }
}

fun notification(title: String): StatusBarNotification? =
    context
        .getSystemService(NotificationManager::class.java)
        .activeNotifications
        .find { it.notification.extras.getString("android.title") == title }

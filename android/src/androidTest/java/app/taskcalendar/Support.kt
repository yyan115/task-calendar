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
 * Removes all data, notifications and the server connection left by an earlier test. The page that
 * asks for permissions counts as dealt with unless [onboarded] is false.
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

/** Pictures are kept without loss. */
internal const val PNG_QUALITY = 100

private const val WAIT_MILLIS = 45_000L
private const val POLL_MILLIS = 100L

/** Asks until there is an answer, or null when the time is up. */
fun <T : Any> poll(
    timeoutMillis: Long = WAIT_MILLIS,
    probe: () -> T?,
): T? {
    val end = SystemClock.elapsedRealtime() + timeoutMillis
    var answer = probe()
    for (attempt in 0 until timeoutMillis / POLL_MILLIS) {
        if (answer != null || SystemClock.elapsedRealtime() >= end) break
        SystemClock.sleep(POLL_MILLIS)
        answer = probe()
    }
    return answer
}

fun <T : Any> waitFor(
    what: String,
    timeoutMillis: Long = WAIT_MILLIS,
    probe: () -> T?,
): T = checkNotNull(poll(timeoutMillis, probe)) { "Timed out waiting for $what" }

fun notification(title: String): StatusBarNotification? =
    context
        .getSystemService(NotificationManager::class.java)
        .activeNotifications
        .find { it.notification.extras.getString("android.title") == title }

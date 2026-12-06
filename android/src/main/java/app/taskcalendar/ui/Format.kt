package app.taskcalendar.ui

import android.content.res.Resources
import app.taskcalendar.R
import app.taskcalendar.core.DraftError
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.sync.SyncError
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
private val dayMonthYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK)
private val longDayMonth = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)
private val longDayMonthYear = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.UK)
private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)
private val shortMonthYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.UK)
private val hourMinute = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

/** "Sat 5 Dec", with the year only when it is not the current one. */
fun shortDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    date.format(if (date.year == today.year) dayMonth else dayMonthYear)

/** "Saturday 5 December". */
fun longDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    date.format(if (date.year == today.year) longDayMonth else longDayMonthYear)

fun shortTime(time: LocalTime): String = time.format(hourMinute)

fun timeRange(start: LocalTime?, end: LocalTime?): String =
    if (start == null) "" else shortTime(start) + (end?.let { "–${shortTime(it)}" } ?: "")

fun monthTitle(month: YearMonth): String = month.format(monthYear)

fun shortMonthTitle(month: YearMonth): String = month.format(shortMonthYear)

/** "Every week", "Every 3 months" or "Does not repeat". */
fun repeatSummary(resources: Resources, repeat: Repeat?): String {
    if (repeat == null) return resources.getString(R.string.does_not_repeat)
    if (repeat.interval == 1) {
        return resources.getString(
            when (repeat.unit) {
                RepeatUnit.DAY -> R.string.every_day
                RepeatUnit.WEEK -> R.string.every_week
                RepeatUnit.MONTH -> R.string.every_month
                RepeatUnit.YEAR -> R.string.every_year
            },
        )
    }
    val plural = when (repeat.unit) {
        RepeatUnit.DAY -> R.plurals.every_days
        RepeatUnit.WEEK -> R.plurals.every_weeks
        RepeatUnit.MONTH -> R.plurals.every_months
        RepeatUnit.YEAR -> R.plurals.every_years
    }
    return resources.getQuantityString(plural, repeat.interval, repeat.interval)
}

fun draftErrorText(resources: Resources, error: DraftError): String = resources.getString(
    when (error) {
        DraftError.TITLE_REQUIRED -> R.string.error_title_required
        DraftError.TITLE_TOO_LONG -> R.string.error_title_too_long
        DraftError.NOTES_TOO_LONG -> R.string.error_notes_too_long
        DraftError.DATE_OUT_OF_RANGE -> R.string.error_date_range
        DraftError.INTERVAL_OUT_OF_RANGE -> R.string.error_interval
        DraftError.START_TIME_REQUIRED -> R.string.error_start_required
        DraftError.END_NOT_AFTER_START -> R.string.error_end_before_start
    },
)

fun syncErrorText(resources: Resources, error: SyncError): String = when (error) {
    SyncError.AddressRequired -> resources.getString(R.string.sync_address_required)
    SyncError.Unreachable -> resources.getString(R.string.sync_unreachable)
    SyncError.InvalidAddress -> resources.getString(R.string.sync_invalid_address)
    SyncError.WrongServer -> resources.getString(R.string.sync_wrong_server)
    SyncError.WrongPassword -> resources.getString(R.string.sync_wrong_password)
    SyncError.TooManyAttempts -> resources.getString(R.string.sync_too_many_attempts)
    is SyncError.Server -> resources.getString(R.string.sync_server_error, error.status)
    SyncError.InvalidResponse -> resources.getString(R.string.sync_invalid_response)
    SyncError.Failed -> resources.getString(R.string.sync_failed)
    SyncError.SignInRequired -> resources.getString(R.string.sync_sign_in_required)
}

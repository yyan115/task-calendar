package app.taskcalendar.ui

import android.content.res.Resources
import android.text.format.DateFormat
import app.taskcalendar.core.DraftError
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.R
import app.taskcalendar.sync.SyncError
import java.time.format.DateTimeFormatter
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap
import java.util.Locale

private val formatters = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

/** A formatter for the way that the language of the phone writes the parts in [skeleton]. */
private fun formatter(skeleton: String): DateTimeFormatter {
    val locale = Display.locale
    return formatters.getOrPut(locale to skeleton) {
        // Some languages write the time of day with letters that java.time does not know.
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton).replace('B', 'a').replace('b', 'a')
        try {
            DateTimeFormatter.ofPattern(pattern, locale)
        } catch (_: IllegalArgumentException) {
            DateTimeFormatter.ofPattern(plainPattern(skeleton), locale)
        }
    }
}

private fun plainPattern(skeleton: String) = when (skeleton) {
    "Hm" -> "HH:mm"
    "hm" -> "h:mm a"
    "ha" -> "h a"
    "dMMMHm" -> "d MMM HH:mm"
    "dMMMhm" -> "d MMM h:mm a"
    "EEEdMMM" -> "EEE d MMM"
    "EEEdMMMy" -> "EEE d MMM y"
    "EEEEdMMMM" -> "EEEE d MMMM"
    "EEEEdMMMMy" -> "EEEE d MMMM y"
    "MMMMy" -> "MMMM y"
    "MMMy" -> "MMM y"
    "dMMM" -> "d MMM"
    else -> "d MMM y"
}

/** "Sat 5 Dec", with the year only when it is not the current one. */
fun shortDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    date.format(formatter(if (date.year == today.year) "EEEdMMM" else "EEEdMMMy"))

/** "Saturday 5 December". */
fun longDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    date.format(formatter(if (date.year == today.year) "EEEEdMMMM" else "EEEEdMMMMy"))

fun shortTime(time: LocalTime): String = time.format(formatter(if (Display.use24Hours) "Hm" else "hm"))

/** "14:00" or "2 PM". */
fun hourLabel(hour: Int): String = LocalTime.of(hour, 0).format(formatter(if (Display.use24Hours) "Hm" else "ha"))

fun timeRange(start: LocalTime?, end: LocalTime?): String =
    if (start == null) "" else shortTime(start) + (end?.let { "–${shortTime(it)}" } ?: "")

fun monthTitle(month: YearMonth): String = month.format(formatter("MMMMy"))

fun shortMonthTitle(month: YearMonth): String = month.format(formatter("MMMy"))

/** "Sat 5 Dec 14:30", for a time in the past or the future such as the last sync. */
fun dateTime(moment: java.time.LocalDateTime): String = moment.format(formatter(if (Display.use24Hours) "dMMMHm" else "dMMMhm"))

/** "5 Dec" and "29 Nov – 5 Dec 2026", the days that a week covers. */
fun weekTitle(first: LocalDate): String {
    val last = first.plusDays(6)
    val start = first.format(formatter(if (first.year == last.year) "dMMM" else "dMMMy"))
    return start + " – " + last.format(formatter("dMMMy"))
}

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

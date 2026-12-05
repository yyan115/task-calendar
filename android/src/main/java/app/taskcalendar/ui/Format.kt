package app.taskcalendar.ui

import app.taskcalendar.core.ItemState
import app.taskcalendar.core.NextDateRule
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
private val dayMonthYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK)
private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)
private val hourMinute = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

fun shortDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    date.format(if (date.year == today.year) dayMonth else dayMonthYear)

fun shortTime(time: LocalTime): String = time.format(hourMinute)

fun timeRange(start: LocalTime?, end: LocalTime?): String =
    if (start == null) "" else shortTime(start) + (end?.let { "–${shortTime(it)}" } ?: "")

fun monthTitle(month: YearMonth): String = month.format(monthYear)

val ItemState.label: String
    get() = when (this) {
        ItemState.REMINDER -> "Reminder"
        ItemState.DUE -> "Due"
        ItemState.OVERDUE -> "Overdue"
        ItemState.PLANNED -> "Planned"
        ItemState.DONE -> "Done"
        ItemState.SKIPPED -> "Skipped"
    }

val RepeatUnit.plural: String
    get() = when (this) {
        RepeatUnit.DAY -> "Days"
        RepeatUnit.WEEK -> "Weeks"
        RepeatUnit.MONTH -> "Months"
        RepeatUnit.YEAR -> "Years"
    }

fun repeatSummary(repeat: Repeat?): String {
    if (repeat == null) return "No repeat"
    val unit = repeat.unit.name.lowercase()
    return if (repeat.interval == 1) "Every $unit" else "Every ${repeat.interval} ${unit}s"
}

val NextDateRule.label: String
    get() = when (this) {
        NextDateRule.FIXED -> "Fixed schedule"
        NextDateRule.FROM_COMPLETION -> "From completion date"
    }

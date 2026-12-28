package app.taskcalendar.ui.calendar

import app.taskcalendar.data.CalendarView
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.calendarTitles
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

private val firstMonth = YearMonth.of(1900, 1)
private val lastMonth = YearMonth.of(2200, 12)

internal val monthCount = ChronoUnit.MONTHS.between(firstMonth, lastMonth).toInt() + 1

internal const val WEEKS_SHOWN = 6

internal fun pageOf(month: YearMonth) =
    ChronoUnit.MONTHS
        .between(firstMonth, month)
        .toInt()
        .coerceIn(0, monthCount - 1)

internal fun monthOf(page: Int): YearMonth = firstMonth.plusMonths(page.toLong())

internal fun weekdays(large: Boolean): List<String> {
    val style = if (large) TextStyle.NARROW else TextStyle.SHORT
    val first = Display.firstDay
    return (0L until DAYS_IN_WEEK).map { first.plus(it).getDisplayName(style, Display.locale) }
}

/** The six weeks that are shown for a month, starting on the first day of the week. */
internal fun gridDays(
    month: YearMonth,
    firstDay: DayOfWeek = Display.firstDay,
): List<LocalDate> {
    val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstDay))
    return (0L until WEEKS_SHOWN * DAYS_IN_WEEK).map { first.plusDays(it) }
}

/** The same day of [month], or its last day when it is shorter. */
internal fun LocalDate.inMonth(month: YearMonth): LocalDate =
    month.atDay(minOf(dayOfMonth, month.lengthOfMonth()))

/** Each view moves by its own step, and keeps the day of the month when it can. */
internal fun CalendarView.step(
    anchor: LocalDate,
    by: Long,
): LocalDate =
    when (this) {
        CalendarView.MONTH -> anchor.inMonth(YearMonth.from(anchor).plusMonths(by))
        CalendarView.WEEK -> anchor.plusWeeks(by)
        CalendarView.DAY -> anchor.plusDays(by)
    }

/** Whether what is shown around [anchor] leaves out [today]. */
internal fun CalendarView.isAway(
    anchor: LocalDate,
    today: LocalDate,
): Boolean =
    when (this) {
        CalendarView.MONTH -> YearMonth.from(anchor) != YearMonth.from(today)
        CalendarView.WEEK -> startOfWeek(anchor) != startOfWeek(today)
        CalendarView.DAY -> anchor != today
    }

internal fun CalendarView.titles(
    anchor: LocalDate,
    today: LocalDate,
) = when (this) {
    CalendarView.MONTH -> {
        val month = YearMonth.from(anchor)
        calendarTitles(month.atDay(1), month.atEndOfMonth(), today)
    }

    CalendarView.WEEK -> {
        val first = startOfWeek(anchor)
        calendarTitles(first, first.plusDays(DAYS_IN_WEEK - 1L), today)
    }

    CalendarView.DAY -> {
        calendarTitles(anchor, anchor, today)
    }
}

package app.taskcalendar.ui.calendar

import app.taskcalendar.ui.Display
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** The first day of the week that holds [date]. */
fun startOfWeek(
    date: LocalDate,
    firstDay: DayOfWeek = Display.firstDay,
): LocalDate = date.with(TemporalAdjusters.previousOrSame(firstDay))

/** The dates that the pagers can reach. Pages count from the first of them. */
private val firstDate = LocalDate.of(1900, 1, 1)
private val lastDate = LocalDate.of(2200, 12, 31)

const val DAYS_IN_WEEK = 7

val dayPageCount = ChronoUnit.DAYS.between(firstDate, lastDate).toInt() + 1

/** Weeks count from the week that holds the first date, on whichever day weeks start. */
val weekPageCount = ChronoUnit.WEEKS.between(firstDate, lastDate).toInt() + 2

fun weekPageOf(
    date: LocalDate,
    firstDay: DayOfWeek = Display.firstDay,
): Int =
    ChronoUnit.WEEKS
        .between(startOfWeek(firstDate, firstDay), startOfWeek(date, firstDay))
        .toInt()
        .coerceIn(0, weekPageCount - 1)

fun weekOfPage(
    page: Int,
    firstDay: DayOfWeek = Display.firstDay,
): LocalDate = startOfWeek(firstDate, firstDay).plusWeeks(page.toLong())

fun dayPageOf(date: LocalDate): Int =
    ChronoUnit.DAYS
        .between(firstDate, date)
        .toInt()
        .coerceIn(0, dayPageCount - 1)

fun dayOfPage(page: Int): LocalDate = firstDate.plusDays(page.toLong())

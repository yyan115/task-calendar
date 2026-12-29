package app.taskcalendar

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import app.taskcalendar.ui.calendarTitles
import java.time.LocalDate
import java.time.YearMonth

/**
 * The header of the calendar shows the longest title that fits, so any of them may be on screen.
 */
fun App.assertTitle(
    first: LocalDate,
    last: LocalDate = first,
) {
    val titles = calendarTitles(first, last).map { hasText(it) }
    onNodeWithTag("month-title").assert(titles.reduce { any, next -> any or next })
}

fun App.assertTitle(month: YearMonth) = assertTitle(month.atDay(1), month.atEndOfMonth())

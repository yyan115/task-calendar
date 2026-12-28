package app.taskcalendar.ui.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.calendarItems
import java.time.LocalDate

private const val ALL_DAY_ROWS_WEEK = 3
private const val ALL_DAY_ROWS_DAY = 8

/** The dates of one page with what each holds. */
private class PageDays(
    val dates: List<LocalDate>,
    val items: Map<LocalDate, List<AgendaItem>>,
) {
    val week: Boolean get() = dates.size == DAYS_IN_WEEK

    fun untimed(date: LocalDate) = items[date].orEmpty().filter { it.startTime == null }

    fun timed(date: LocalDate) = items[date].orEmpty().filter { it.startTime != null }
}

@Composable
internal fun TimePage(
    grid: TimeGrid,
    first: LocalDate,
    days: Int,
) {
    val page =
        remember(grid.data, first, days, grid.today) {
            val dates = List(days) { first.plusDays(it.toLong()) }
            val data = grid.data
            val items = calendarItems(data.entries, data.records, first, dates.last(), grid.today)
            PageDays(dates, items.groupBy { it.date })
        }
    Column(Modifier.fillMaxSize().testTag(if (page.week) "week-view" else "day-view")) {
        Row(Modifier.fillMaxWidth().padding(start = grid.axisWidth)) {
            page.dates.forEach {
                DayHeader(it, grid.today, page.week, grid.actions.openDay, Modifier.weight(1f))
            }
        }
        AllDayStrip(grid, page)
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Hours(grid, page)
    }
}

@Composable
private fun AllDayStrip(
    grid: TimeGrid,
    page: PageDays,
) {
    if (page.dates.all { page.untimed(it).isEmpty() }) return
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Box(
            Modifier.width(grid.axisWidth).padding(end = 6.dp, top = 2.dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            Text(
                stringResource(R.string.all_day),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        page.dates.forEach { date ->
            AllDayColumn(
                date = date,
                items = page.untimed(date),
                limit = if (page.week) ALL_DAY_ROWS_WEEK else ALL_DAY_ROWS_DAY,
                actions = grid.actions,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ColumnScope.Hours(
    grid: TimeGrid,
    page: PageDays,
) {
    Row(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("time-scroll")
            .verticalScroll(grid.scroll)
            .padding(bottom = grid.addSpace),
    ) {
        HourAxis(grid.axisWidth, grid.hourHeight)
        page.dates.forEach { date ->
            DayColumn(
                grid = grid,
                date = date,
                items = page.timed(date),
                wide = !page.week,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

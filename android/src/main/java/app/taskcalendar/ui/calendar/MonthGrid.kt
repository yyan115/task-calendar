package app.taskcalendar.ui.calendar

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.taskcalendar.core.calendarItems
import app.taskcalendar.ui.Display
import java.time.LocalDate
import java.time.YearMonth

private val WeekLine = 0.5.dp

@Composable
internal fun MonthGrid(
    month: YearMonth,
    state: CalendarState,
    onDay: (LocalDate) -> Unit,
    addSpace: Dp,
) {
    val data = state.data
    val today = state.today
    val selected = state.selected
    val days = remember(month, Display.firstDay) { gridDays(month) }
    val items =
        remember(data, month, today) {
            calendarItems(data.entries, data.records, days.first(), days.last(), today)
                .groupBy { it.date }
        }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sizes = cellSizes(maxWidth, maxHeight)
        // Weeks that scroll can move clear of the add button.
        val scrolls = sizes.rowHeight * WEEKS_SHOWN > maxHeight + 1.dp
        val scrolling =
            if (scrolls) {
                Modifier.verticalScroll(rememberScrollState()).padding(bottom = addSpace)
            } else {
                Modifier
            }
        Column(scrolling) {
            days.chunked(DAYS_IN_WEEK).forEach { week ->
                HorizontalDivider(
                    thickness = WeekLine,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Row(Modifier.fillMaxWidth().height(sizes.rowHeight - WeekLine)) {
                    week.forEach { day ->
                        DayCell(
                            day =
                                DayContent(
                                    date = day,
                                    items = items[day].orEmpty(),
                                    inMonth = YearMonth.from(day) == month,
                                    today = day == today,
                                    selected = day == selected,
                                ),
                            today = today,
                            sizes = sizes,
                            onTap = { onDay(day) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

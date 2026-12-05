package app.taskcalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.ItemState
import app.taskcalendar.core.calendarItems
import app.taskcalendar.data.CalendarData
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

private val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun CalendarScreen(
    data: CalendarData,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onOpen: (String) -> Unit,
    onTick: (TickTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    var shown by rememberSaveable { mutableStateOf(YearMonth.from(selected).toString()) }
    val month = YearMonth.parse(shown)
    // Six weeks starting on Monday.
    val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = (0L until 42).map { first.plusDays(it) }
    val marks = remember(data, first, today) {
        calendarItems(data.entries, data.records, first, days.last(), today).groupBy { it.date }
    }
    val selectedItems = remember(data, selected, today) {
        calendarItems(data.entries, data.records, selected, selected, today)
    }

    // One scrolling list, so the day's entries stay reachable on short and wide screens.
    // The bottom space lets the last card scroll clear of the add button.
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
        item(key = "month") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { shown = month.minusMonths(1).toString() },
                        modifier = Modifier.semantics { contentDescription = "Previous month" },
                    ) { Text("‹", style = MaterialTheme.typography.titleLarge) }
                    Text(
                        monthTitle(month),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { shown = month.plusMonths(1).toString() },
                        modifier = Modifier.semantics { contentDescription = "Next month" },
                    ) { Text("›", style = MaterialTheme.typography.titleLarge) }
                    TextButton(onClick = {
                        shown = YearMonth.from(today).toString()
                        onSelect(today)
                    }) { Text("Today") }
                }
                Row(Modifier.fillMaxWidth()) {
                    weekdays.forEach {
                        Text(
                            it,
                            Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                days.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            DayCell(
                                day = day,
                                items = marks[day].orEmpty(),
                                inMonth = YearMonth.from(day) == month,
                                isToday = day == today,
                                isSelected = day == selected,
                                onClick = { onSelect(day) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                SectionTitle(shortDate(selected, today))
                if (selectedItems.isEmpty()) Muted("No entries")
            }
        }
        items(selectedItems, key = { "${it.entryId}:${it.date}" }) {
            ItemCard(it, showDate = false, today = today, onOpen = onOpen, onTick = onTick)
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    items: List<AgendaItem>,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier
            .height(46.dp)
            .padding(1.dp)
            .background(if (isSelected) colors.secondaryContainer else Color.Transparent, shape)
            .border(1.dp, if (isToday) colors.primary else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .testTag("day-$day"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            day.dayOfMonth.toString(),
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.alpha(if (inMonth) 1f else 0.4f).padding(top = 4.dp),
        )
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items.take(4).forEach {
                val color = when (it.state) {
                    ItemState.OVERDUE -> colors.error
                    ItemState.DUE, ItemState.REMINDER -> colors.primary
                    ItemState.DONE -> Color(0xFF2E9E5B)
                    ItemState.SKIPPED, ItemState.PLANNED -> colors.outline
                }
                Box(Modifier.size(6.dp).background(color, CircleShape))
            }
        }
    }
}

package app.taskcalendar.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.taskcalendar.core.dueList
import app.taskcalendar.data.CalendarData
import java.time.LocalDate

@Composable
fun DueScreen(
    data: CalendarData,
    today: LocalDate,
    onOpen: (String) -> Unit,
    onTick: (TickTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val due = remember(data, today) { dueList(data.entries, data.records, today) }
    val sections = listOf("Overdue" to due.overdue, "Today" to due.today, "Upcoming" to due.upcoming)
    LazyColumn(modifier.fillMaxSize()) {
        sections.forEach { (title, list) ->
            item(key = title) { SectionTitle(title) }
            if (list.isEmpty()) item(key = "$title-empty") { Muted("None") }
            items(list, key = { "$title-${it.entryId}" }) {
                ItemCard(it, showDate = true, today = today, onOpen = onOpen, onTick = onTick)
            }
        }
    }
}

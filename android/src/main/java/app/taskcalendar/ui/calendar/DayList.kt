package app.taskcalendar.ui.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.calendarItems
import app.taskcalendar.data.CalendarData
import app.taskcalendar.ui.ItemActions
import app.taskcalendar.ui.ItemRow
import app.taskcalendar.ui.longDate
import java.time.LocalDate

/**
 * The tasks and events of one day: in a bottom sheet on phones, beside the month on wide screens.
 */
@Composable
fun DayList(
    day: LocalDate,
    data: CalendarData,
    today: LocalDate,
    actions: ItemActions,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dayItems =
        remember(data, day, today) { calendarItems(data.entries, data.records, day, day, today) }
    Column(modifier.fillMaxWidth().testTag("day-list")) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                longDate(day, today),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add))
            }
        }
        if (dayItems.isEmpty()) {
            Text(
                stringResource(R.string.nothing_scheduled),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
        }
        LazyColumn(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 16.dp)) {
            items(dayItems, key = { "${it.entryId}:${it.date}" }) {
                ItemRow(it, today = today, showDate = false, actions = actions)
            }
        }
    }
}

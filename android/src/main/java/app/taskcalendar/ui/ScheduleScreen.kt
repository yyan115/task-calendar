package app.taskcalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.DueList
import app.taskcalendar.core.dueList
import app.taskcalendar.data.CalendarData
import app.taskcalendar.ui.components.AddButtonSpace
import java.time.LocalDate

private val ReadableWidth = 640.dp
private const val TODAY = "today"

/** The next occurrence of everything: overdue, today and upcoming. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    data: CalendarData,
    today: LocalDate,
    actions: ItemActions,
    modifier: Modifier = Modifier,
) {
    val due = remember(data, today) { dueList(data.entries, data.records, today) }
    val empty = due.overdue.isEmpty() && due.today.isEmpty() && due.upcoming.isEmpty()

    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        // A readable width on tablets.
        Column(Modifier.widthIn(max = ReadableWidth).fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.schedule), Modifier.semantics { heading() })
                },
            )
            if (empty) NothingScheduled() else DueSections(due, today, actions)
        }
    }
}

@Composable
private fun NothingScheduled() {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            stringResource(R.string.nothing_scheduled),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One group of the schedule. Without [emptyText] an empty section is left out. */
private class Section(
    val key: String,
    val title: String,
    val titleColor: Color,
    val items: List<AgendaItem>,
    val emptyText: String? = null,
)

@Composable
private fun DueSections(
    due: DueList,
    today: LocalDate,
    actions: ItemActions,
) {
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant
    val sections =
        listOf(
            Section("overdue", stringResource(R.string.overdue), colors.error, due.overdue),
            Section(
                TODAY,
                stringResource(R.string.today),
                muted,
                due.today,
                stringResource(R.string.nothing_due_today),
            ),
            Section("upcoming", stringResource(R.string.upcoming), muted, due.upcoming),
        )
    LazyColumn(
        Modifier.testTag("schedule-list"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = AddButtonSpace),
    ) {
        sections.forEach { section(it, today, actions) }
    }
}

private fun LazyListScope.section(
    section: Section,
    today: LocalDate,
    actions: ItemActions,
) {
    val items = section.items
    val key = section.key
    if (items.isEmpty() && section.emptyText == null) return
    item(key = key) {
        Text(
            section.title,
            style = MaterialTheme.typography.titleSmall,
            color = section.titleColor,
            modifier =
                Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp).semantics {
                    heading()
                },
        )
    }
    if (items.isEmpty()) {
        item(key = "$key-empty") {
            Text(
                section.emptyText.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
    itemsIndexed(items, key = { _, item -> "$key:${item.entryId}" }) { index, item ->
        GroupedRow(first = index == 0, last = index == items.lastIndex) {
            // The rows under "Today" leave the date to the title of their section.
            ItemRow(item, today = today, showDate = key != TODAY, actions = actions)
        }
    }
}

/** The rows of a section form one rounded group, with a line between them. */
@Composable
private fun GroupedRow(
    first: Boolean,
    last: Boolean,
    content: @Composable () -> Unit,
) {
    val top = if (first) 16.dp else 0.dp
    val bottom = if (last) 16.dp else 0.dp
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        content()
        if (!last) {
            HorizontalDivider(
                Modifier.padding(start = 56.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

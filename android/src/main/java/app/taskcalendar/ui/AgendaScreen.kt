package app.taskcalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.dueList
import app.taskcalendar.data.CalendarData
import java.time.LocalDate

/** The next occurrence of everything: overdue, today and upcoming. */
@Composable
fun AgendaScreen(
    data: CalendarData,
    today: LocalDate,
    actions: ItemActions,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val due = remember(data, today) { dueList(data.entries, data.records, today) }
    val empty = due.overdue.isEmpty() && due.today.isEmpty() && due.upcoming.isEmpty()
    val titles = Triple(
        stringResource(R.string.overdue),
        stringResource(R.string.today),
        stringResource(R.string.upcoming),
    )
    val nothingToday = stringResource(R.string.nothing_due_today)
    val errorColor = MaterialTheme.colorScheme.error
    val titleColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        // A readable width on tablets.
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.agenda),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                FilledTonalIconButton(onClick = onAdd) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add))
                }
            }
            if (empty) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        stringResource(R.string.nothing_scheduled),
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                    )
                    FilledTonalButton(onClick = onAdd) { Text(stringResource(R.string.add)) }
                }
            } else {
                LazyColumn(
                    Modifier.testTag("agenda-list"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                ) {
                    section("overdue", titles.first, errorColor, due.overdue, null, today, actions)
                    section("today", titles.second, titleColor, due.today, nothingToday, today, actions)
                    section("upcoming", titles.third, titleColor, due.upcoming, null, today, actions)
                }
            }
        }
    }
}

/** A titled group of rows. Without [emptyText] an empty section is left out. */
private fun LazyListScope.section(
    key: String,
    title: String,
    titleColor: Color,
    items: List<AgendaItem>,
    emptyText: String?,
    today: LocalDate,
    actions: ItemActions,
) {
    if (items.isEmpty() && emptyText == null) return
    item(key = key) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = titleColor,
            modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        )
    }
    if (items.isEmpty()) {
        item(key = "$key-empty") {
            Text(
                emptyText.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
    itemsIndexed(items, key = { _, item -> "$key:${item.entryId}" }) { index, item ->
        // The rows of a section form one rounded group.
        val top = if (index == 0) 16.dp else 0.dp
        val bottom = if (index == items.lastIndex) 16.dp else 0.dp
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(top, top, bottom, bottom))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            ItemRow(item, today = today, showDate = true, actions = actions)
            if (index < items.lastIndex) {
                HorizontalDivider(
                    Modifier.padding(start = 56.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

package app.taskcalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.taskcalendar.core.Action
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.ItemState
import app.taskcalendar.R
import app.taskcalendar.ui.components.AppMenu
import app.taskcalendar.ui.components.AppMenuItem
import app.taskcalendar.ui.components.CheckCircle
import app.taskcalendar.ui.theme.onColor
import java.time.LocalDate

/** What can be done with an item from a list. */
class ItemActions(
    val open: (entryId: String) -> Unit,
    /** Records the result for today without asking anything. */
    val record: (item: AgendaItem, action: Action) -> Unit,
    /** Opens the dialog with date and remark. */
    val edit: (item: AgendaItem, action: Action) -> Unit,
)

/** One task or event, with a round button that marks a due task as done. */
@Composable
fun ItemRow(
    item: AgendaItem,
    today: LocalDate,
    showDate: Boolean,
    actions: ItemActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val pending = item.state == ItemState.DUE || item.state == ItemState.OVERDUE
    val closed = item.state == ItemState.DONE || item.state == ItemState.SKIPPED
    Row(
        modifier
            .fillMaxWidth()
            .clickable { actions.open(item.entryId) }
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag("row-${item.title}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Leading(item, actions)
        Column(Modifier.weight(1f).padding(start = 4.dp, end = 4.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (closed) colors.onSurfaceVariant else colors.onSurface,
                textDecoration = if (item.state == ItemState.DONE) TextDecoration.LineThrough else null,
            )
            val details = details(item, today, showDate)
            if (details.isNotEmpty()) {
                Text(
                    details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.state == ItemState.OVERDUE) colors.error else colors.onSurfaceVariant,
                )
            }
            if (item.remark.isNotEmpty()) {
                Text(item.remark, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        if (pending) Overflow(item, actions)
    }
}

@Composable
private fun details(item: AgendaItem, today: LocalDate, showDate: Boolean): String {
    val resources = LocalResources.current
    return listOfNotNull(
        when {
            item.state == ItemState.OVERDUE -> stringResource(R.string.overdue_since, shortDate(item.date, today))
            item.state == ItemState.SKIPPED -> stringResource(R.string.skipped)
            showDate -> shortDate(item.date, today)
            else -> null
        },
        timeRange(item.startTime, item.endTime).ifEmpty { null },
        item.repeat?.let { repeatSummary(resources, it) },
    ).joinToString(" · ")
}

@Composable
private fun Leading(item: AgendaItem, actions: ItemActions) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    when (item.state) {
        ItemState.DUE, ItemState.OVERDUE -> {
            // The ring fills when it is tapped, before the list has caught up with the change.
            var tapped by remember(item.state) { mutableStateOf(false) }
            val tone = if (item.state == ItemState.OVERDUE) colors.error else colors.primary
            CheckCircle(
                checked = tapped,
                color = tone,
                onColor = onColor(tone),
                description = stringResource(R.string.mark_done, item.title),
                onClick = {
                    tapped = true
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    actions.record(item, Action.DONE)
                },
            )
        }
        ItemState.DONE -> CheckCircle(
            checked = true,
            color = colors.primary,
            onColor = onColor(colors.primary),
            description = stringResource(R.string.edit_record_of, item.title),
            onClick = { actions.edit(item, Action.DONE) },
        )
        ItemState.SKIPPED -> {
            val description = stringResource(R.string.edit_record_of, item.title)
            IconButton(onClick = { actions.edit(item, Action.SKIPPED) }) {
                Icon(painterResource(R.drawable.ic_skip_circle), contentDescription = description, tint = colors.outline)
            }
        }
        ItemState.PLANNED -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(10.dp).border(1.5.dp, colors.outline, CircleShape))
        }
        ItemState.EVENT -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(12.dp).background(colors.tertiary, CircleShape))
        }
    }
}

@Composable
private fun Overflow(item: AgendaItem, actions: ItemActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                painterResource(R.drawable.ic_more),
                contentDescription = stringResource(R.string.more_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppMenu(expanded = open, onDismiss = { open = false }) {
            AppMenuItem(
                text = stringResource(R.string.skip),
                icon = R.drawable.ic_skip_circle,
                onClick = {
                    open = false
                    actions.record(item, Action.SKIPPED)
                },
            )
            AppMenuItem(
                text = stringResource(R.string.done_with_remark),
                icon = R.drawable.ic_edit,
                onClick = {
                    open = false
                    actions.edit(item, Action.DONE)
                },
            )
        }
    }
}

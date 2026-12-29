package app.taskcalendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.NextDateRule
import app.taskcalendar.ui.components.readingWidth
import app.taskcalendar.ui.theme.LocalItemTones
import java.time.LocalDate

@Composable
internal fun DetailHeader(
    entry: Entry,
    pending: LocalDate?,
    today: LocalDate,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TypeBadge(entry.type)
        Text(
            entry.title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        val date =
            when {
                entry.type == EntryType.EVENT -> longDate(entry.date, today)
                pending == null -> stringResource(R.string.completed)
                else -> null
            }
        val time = timeRange(entry.startTime, entry.endTime)
        val line = listOfNotNull(date, time.ifEmpty { null }).joinToString(" · ")
        if (line.isNotEmpty()) {
            Text(
                line,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TypeBadge(type: EntryType) {
    val task = type == EntryType.TASK
    val tones = LocalItemTones.current
    val tone = if (task) tones.task else tones.event
    Surface(
        color = tone.container,
        contentColor = tone.content,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            stringResource(if (task) R.string.task else R.string.event),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** The occurrence that is waiting, with the buttons that settle it. */
@Composable
internal fun PendingCard(
    entry: Entry,
    pending: LocalDate,
    today: LocalDate,
    onResult: (ResultTarget) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DueDate(entry, pending, today)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onResult(ResultTarget(entry.id, pending, Action.DONE)) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.done)) }
                OutlinedButton(
                    onClick = { onResult(ResultTarget(entry.id, pending, Action.SKIPPED)) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.skip)) }
            }
        }
    }
}

@Composable
private fun DueDate(
    entry: Entry,
    pending: LocalDate,
    today: LocalDate,
) {
    val colors = MaterialTheme.colorScheme
    val overdue = pending < today
    Column {
        Text(
            stringResource(if (entry.repeat == null) R.string.due else R.string.next_due),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
        )
        Text(
            if (overdue) {
                stringResource(R.string.overdue_since, shortDate(pending, today))
            } else {
                longDate(pending, today)
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (overdue) colors.error else colors.onSurface,
        )
    }
}

@Composable
internal fun Facts(entry: Entry) {
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (entry.repeat != null) Fact(stringResource(R.string.repeat), repetition(entry))
        Fact(
            stringResource(R.string.reminder),
            entry.alertTime?.let(::shortTime) ?: stringResource(R.string.reminder_off),
        )
        if (entry.notes.isNotEmpty()) Fact(stringResource(R.string.notes), entry.notes)
    }
}

/** How an entry repeats, and for a task what the next date counts from. */
@Composable
private fun repetition(entry: Entry): String {
    val repeat = repeatSummary(LocalResources.current, entry.repeat)
    if (entry.type != EntryType.TASK) return repeat
    val fixed = entry.rule == NextDateRule.FIXED
    val rule = if (fixed) R.string.fixed_schedule else R.string.after_completion
    return "$repeat · ${stringResource(rule)}"
}

@Composable
private fun Fact(
    label: String,
    value: String,
) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val style = MaterialTheme.typography.bodyLarge
        Text(value, Modifier.widthIn(max = readingWidth(style)), style = style)
    }
}

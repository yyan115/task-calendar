package app.taskcalendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.NextDateRule
import app.taskcalendar.core.Record
import app.taskcalendar.core.pendingDue
import app.taskcalendar.ui.theme.LocalItemTones
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    entry: Entry,
    records: List<Record>,
    today: LocalDate,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onResult: (ResultTarget) -> Unit,
    onDelete: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val task = entry.type == EntryType.TASK
    val pending = pendingDue(entry, records)
    val history = records.sortedByDescending { it.dueDate }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) {
                        Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit))
                    }
                    IconButton(onClick = { confirming = true }) {
                        Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("detail"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            ) {
                item(key = "header") { Header(entry, pending, today) }
                if (pending != null) {
                    item(key = "pending") { Pending(entry, pending, today, onResult) }
                }
                item(key = "facts") { Facts(entry) }
                if (task) {
                    item(key = "history") {
                        Text(
                            stringResource(R.string.history),
                            style = MaterialTheme.typography.titleMedium,
                            modifier =
                                Modifier.padding(top = 24.dp, bottom = 12.dp).semantics {
                                    heading()
                                },
                        )
                    }
                    if (history.isEmpty()) {
                        item(key = "no-history") {
                            Text(
                                stringResource(R.string.no_history),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    itemsIndexed(history, key = { _, record -> record.id }) { index, record ->
                        HistoryRow(record, today, last = index == history.lastIndex) {
                            onResult(ResultTarget(entry.id, record.dueDate, record.action))
                        }
                    }
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = {
                Text(stringResource(if (task) R.string.delete_task else R.string.delete_event))
            },
            text = {
                // Scrolls when the text is large and the screen short.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        stringResource(
                            if (task) {
                                R.string.delete_task_message
                            } else {
                                R.string.delete_event_message
                            },
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onDelete()
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun Header(
    entry: Entry,
    pending: LocalDate?,
    today: LocalDate,
) {
    val tones = LocalItemTones.current
    val tone = if (entry.type == EntryType.TASK) tones.task else tones.event
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = tone.container,
            contentColor = tone.content,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                stringResource(if (entry.type == EntryType.TASK) R.string.task else R.string.event),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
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
private fun Pending(
    entry: Entry,
    pending: LocalDate,
    today: LocalDate,
    onResult: (ResultTarget) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(
                    stringResource(if (entry.repeat == null) R.string.due else R.string.next_due),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    if (pending < today) {
                        stringResource(R.string.overdue_since, shortDate(pending, today))
                    } else {
                        longDate(pending, today)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (pending < today) colors.error else colors.onSurface,
                )
            }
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
private fun Facts(entry: Entry) {
    val resources = LocalResources.current
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (entry.repeat != null) {
            var repeat = repeatSummary(resources, entry.repeat)
            if (entry.type == EntryType.TASK) {
                val rule =
                    if (entry.rule ==
                        NextDateRule.FIXED
                    ) {
                        R.string.fixed_schedule
                    } else {
                        R.string.after_completion
                    }
                repeat = "$repeat · ${stringResource(rule)}"
            }
            Fact(stringResource(R.string.repeat), repeat)
        }
        Fact(
            stringResource(R.string.reminder),
            entry.alertTime?.let(::shortTime) ?: stringResource(R.string.reminder_off),
        )
        if (entry.notes.isNotEmpty()) Fact(stringResource(R.string.notes), entry.notes)
    }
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
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** One record on the history timeline. */
@Composable
private fun HistoryRow(
    record: Record,
    today: LocalDate,
    last: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val done = record.action == Action.DONE
    val line = colors.outlineVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            // The line to the next record, drawn behind so the row keeps the height of its text.
            .drawBehind {
                if (last) return@drawBehind
                val x =
                    if (layoutDirection ==
                        LayoutDirection.Rtl
                    ) {
                        size.width - 12.dp.toPx()
                    } else {
                        12.dp.toPx()
                    }
                drawLine(
                    line,
                    Offset(x, 28.dp.toPx()),
                    Offset(x, size.height),
                    strokeWidth = 2.dp.toPx(),
                )
            }.testTag("history-${record.dueDate}"),
    ) {
        Icon(
            painterResource(if (done) R.drawable.ic_check_circle else R.drawable.ic_skip_circle),
            contentDescription = null,
            tint = if (done) colors.primary else colors.outline,
            modifier = Modifier.size(24.dp),
        )
        Column(Modifier.padding(start = 16.dp, bottom = 20.dp)) {
            Text(
                stringResource(
                    if (done) R.string.done_on else R.string.skipped_on,
                    shortDate(record.actedDate, today),
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.due_on, shortDate(record.dueDate, today)),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            if (record.remark.isNotEmpty()) {
                Text(record.remark, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

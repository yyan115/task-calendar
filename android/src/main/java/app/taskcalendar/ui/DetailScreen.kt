package app.taskcalendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Record
import app.taskcalendar.core.pendingDue
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    entry: Entry,
    records: List<Record>,
    today: LocalDate,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onTick: (TickTarget) -> Unit,
    onDelete: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val task = entry.type == EntryType.TASK
    val pending = pendingDue(entry, records)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(entry.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") }
                },
                actions = { TextButton(onClick = onEdit) { Text("Edit") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).padding(horizontal = 16.dp).testTag("detail")) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Fact("Type", if (task) "Task" else "Reminder")
                    if (task) {
                        Fact("Next due", pending?.let { shortDate(it, today) } ?: "Completed")
                    } else {
                        Fact("Date", shortDate(entry.date, today))
                    }
                    if (entry.startTime != null) Fact("Time", timeRange(entry.startTime, entry.endTime))
                    val rule = if (task && entry.repeat != null) ", ${entry.rule.label.lowercase()}" else ""
                    Fact("Repeat", repeatSummary(entry.repeat) + rule)
                    Fact("Notification", entry.alertTime?.let(::shortTime) ?: "Off")
                    if (entry.notes.isNotEmpty()) Fact("Notes", entry.notes)
                    if (pending != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onTick(TickTarget(entry.id, pending, Action.DONE)) }) { Text("Done") }
                            OutlinedButton(onClick = { onTick(TickTarget(entry.id, pending, Action.SKIPPED)) }) {
                                Text("Skip")
                            }
                        }
                    }
                }
            }
            if (task) {
                item { SectionTitle("History") }
                if (records.isEmpty()) item { Muted("No history") }
                items(records.sortedByDescending { it.dueDate }, key = { it.id }) { record ->
                    val result = if (record.action == Action.DONE) "Done" else "Skipped"
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable { onTick(TickTarget(entry.id, record.dueDate, record.action)) }
                            .padding(vertical = 8.dp)
                            .testTag("history-${record.dueDate}"),
                    ) {
                        Text("$result ${shortDate(record.actedDate, today)}")
                        Muted("Due ${shortDate(record.dueDate, today)}")
                        if (record.remark.isNotEmpty()) Muted(record.remark)
                    }
                    HorizontalDivider()
                }
            }
            item {
                TextButton(onClick = { confirming = true }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Delete entry") },
            text = { Text("The entry and its history will be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onDelete()
                }) { Text("Confirm delete") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

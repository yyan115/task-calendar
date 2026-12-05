package app.taskcalendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.taskcalendar.core.Action
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.ItemState
import app.taskcalendar.core.MAX_REMARK
import app.taskcalendar.core.Record
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** The occurrence a tick dialog is for. */
data class TickTarget(val entryId: String, val dueDate: LocalDate, val action: Action) {
    fun encode() = "$entryId|$dueDate|${action.name}"

    companion object {
        fun decode(text: String): TickTarget {
            val (id, date, action) = text.split('|')
            return TickTarget(id, LocalDate.parse(date), Action.valueOf(action))
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier)
}

@Composable
fun ItemCard(
    item: AgendaItem,
    showDate: Boolean,
    today: LocalDate,
    onOpen: (String) -> Unit,
    onTick: (TickTarget) -> Unit,
) {
    Card(
        onClick = { onOpen(item.entryId) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        // Stated because dynamic colours can otherwise resolve to the muted text colour.
        colors = CardDefaults.cardColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Column(Modifier.padding(12.dp).testTag("item-${item.title}")) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            val details = listOf(
                if (showDate) shortDate(item.date, today) else "",
                timeRange(item.startTime, item.endTime),
                item.state.label,
            ).filter { it.isNotEmpty() }.joinToString(" · ")
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = if (item.state == ItemState.OVERDUE) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.remark.isNotEmpty()) Muted(item.remark)
            if (item.state == ItemState.DUE || item.state == ItemState.OVERDUE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onTick(TickTarget(item.entryId, item.date, Action.DONE)) }) {
                        Text("Done")
                    }
                    OutlinedButton(onClick = { onTick(TickTarget(item.entryId, item.date, Action.SKIPPED)) }) {
                        Text("Skip")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

/** A labelled button that opens a date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit, latest: LocalDate? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label)
        OutlinedButton(onClick = { open = true }) { Text(shortDate(date)) }
    }
    if (!open) return
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    val picked = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    onChange(if (latest != null && picked > latest) latest else picked)
                }
                open = false
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
    ) { DatePicker(state) }
}

/** A labelled button that opens a time picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String, time: LocalTime?, onChange: (LocalTime) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label)
        OutlinedButton(onClick = { open = true }) { Text(time?.let(::shortTime) ?: "None") }
    }
    if (!open) return
    val initial = time ?: LocalTime.of(9, 0)
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton(onClick = {
                onChange(LocalTime.of(state.hour, state.minute))
                open = false
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        text = { TimePicker(state) },
    )
}

@Composable
fun TickDialog(
    title: String,
    target: TickTarget,
    record: Record?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Action, LocalDate, String) -> Unit,
    onRemove: () -> Unit,
) {
    var action by rememberSaveable(target.encode()) { mutableStateOf(target.action) }
    var actedDate by rememberSaveable(target.encode()) { mutableStateOf((record?.actedDate ?: today).toString()) }
    var remark by rememberSaveable(target.encode()) { mutableStateOf(record?.remark.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Muted("Due ${shortDate(target.dueDate, today)}")
                Choices(listOf(Action.DONE to "Done", Action.SKIPPED to "Skipped"), action) { action = it }
                DateField("Date", LocalDate.parse(actedDate), { actedDate = it.toString() }, latest = today)
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it.take(MAX_REMARK) },
                    label = { Text("Remark") },
                    modifier = Modifier.fillMaxWidth().testTag("remark"),
                )
                if (record != null) TextButton(onClick = onRemove) { Text("Remove record") }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(action, LocalDate.parse(actedDate), remark) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

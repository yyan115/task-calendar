package app.taskcalendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.taskcalendar.core.DEFAULT_ALERT_TIME
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.MAX_NOTES
import app.taskcalendar.core.MAX_TITLE
import app.taskcalendar.core.NextDateRule
import app.taskcalendar.core.Record
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.core.defaultRule
import app.taskcalendar.core.shownDate
import app.taskcalendar.core.validate
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    entry: Entry?,
    records: List<Record>,
    initialDate: LocalDate,
    onCancel: () -> Unit,
    onSave: (EntryDraft) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(entry?.title.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(entry?.type ?: EntryType.TASK) }
    var date by rememberSaveable { mutableStateOf((entry?.let { shownDate(it, records) } ?: initialDate).toString()) }
    var allDay by rememberSaveable { mutableStateOf(entry?.startTime == null) }
    var start by rememberSaveable { mutableStateOf((entry?.startTime ?: LocalTime.of(9, 0)).toString()) }
    var end by rememberSaveable { mutableStateOf(entry?.endTime?.toString()) }
    var unit by rememberSaveable { mutableStateOf(entry?.repeat?.unit) }
    var interval by rememberSaveable { mutableStateOf((entry?.repeat?.interval ?: 1).toString()) }
    var chosenRule by rememberSaveable { mutableStateOf(entry?.takeIf { it.repeat != null }?.rule) }
    var notify by rememberSaveable { mutableStateOf(entry == null || entry.alertTime != null) }
    var chosenAlert by rememberSaveable { mutableStateOf(entry?.alertTime?.toString()) }
    var notes by rememberSaveable { mutableStateOf(entry?.notes.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    // An interval that is not a number becomes 0, which validation rejects.
    val repeat = unit?.let { Repeat(it, interval.toIntOrNull() ?: 0) }
    val rule = chosenRule ?: defaultRule(repeat)
    val alert = chosenAlert?.let(LocalTime::parse) ?: if (allDay) DEFAULT_ALERT_TIME else LocalTime.parse(start)

    fun save() {
        val draft = EntryDraft(
            title = title,
            type = type,
            date = LocalDate.parse(date),
            startTime = if (allDay) null else LocalTime.parse(start),
            endTime = if (allDay) null else end?.let(LocalTime::parse),
            repeat = repeat,
            rule = if (type == EntryType.TASK && repeat != null) rule else NextDateRule.FIXED,
            alertTime = if (notify) alert else null,
            notes = notes,
        )
        error = validate(draft)
        if (error == null) onSave(draft)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (entry == null) "New entry" else "Edit entry") },
                navigationIcon = { TextButton(onClick = onCancel) { Text("Cancel") } },
                actions = { TextButton(onClick = ::save) { Text("Save") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            // Outside the scrolling part, so it is visible wherever the form is scrolled to.
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(MAX_TITLE) },
                    label = { Text("Title") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("title"),
                )
                Choices(listOf(EntryType.TASK to "Task", EntryType.REMINDER to "Reminder"), type) { type = it }
                DateField(
                    if (entry != null && type == EntryType.TASK) "Next due date" else "Date",
                    LocalDate.parse(date),
                    { date = it.toString() },
                )
                Toggle("All day", allDay) { allDay = it }
                if (!allDay) {
                    TimeField("Start time", LocalTime.parse(start), { start = it.toString() })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TimeField("End time", end?.let(LocalTime::parse), { end = it.toString() })
                        if (end != null) TextButton(onClick = { end = null }) { Text("Clear") }
                    }
                }
                SectionTitle("Repeat")
                Choices(
                    listOf<Pair<RepeatUnit?, String>>(null to "None") + RepeatUnit.entries.map { it to it.plural },
                    unit,
                ) { unit = it }
                if (unit != null) {
                    OutlinedTextField(
                        value = interval,
                        onValueChange = { text -> interval = text.filter(Char::isDigit).take(3) },
                        label = { Text("Interval") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("interval"),
                    )
                    if (type == EntryType.TASK) {
                        SectionTitle("Next date")
                        Choices(NextDateRule.entries.map { it to it.label }, rule) { chosenRule = it }
                    }
                }
                Toggle("Notification", notify) { notify = it }
                if (notify) TimeField("Notification time", alert, { chosenAlert = it.toString() })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(MAX_NOTES) },
                    label = { Text("Notes") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag("switch-$label"))
    }
}

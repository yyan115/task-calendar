package app.taskcalendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.MAX_NOTES
import app.taskcalendar.core.MAX_TITLE
import app.taskcalendar.core.NextDateRule
import java.time.LocalDate
import java.time.LocalTime

private val FormWidth = 640.dp
private const val NOTES_LINES = 3

/** The fields of the form, in one scrolling column. */
@Composable
internal fun EditorFields(
    form: EditorForm,
    wasRepeating: Boolean,
    update: FormUpdate,
) {
    Column(
        Modifier
            .widthIn(max = FormWidth)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .testTag("editor"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = form.title,
            onValueChange = { update { copy(title = it.take(MAX_TITLE)) } },
            label = { Text(stringResource(R.string.title)) },
            textStyle = MaterialTheme.typography.titleLarge,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().testTag("title"),
        )
        TypeSelector(form.type) { update { copy(type = it) } }
        DateAndTime(form, wasRepeating, update)
        Repetition(form, update)
        Notification(form, update)
        OutlinedTextField(
            value = form.notes,
            onValueChange = { update { copy(notes = it.take(MAX_NOTES)) } },
            label = { Text(stringResource(R.string.notes)) },
            minLines = NOTES_LINES,
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).testTag("notes"),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeSelector(
    type: EntryType,
    onChange: (EntryType) -> Unit,
) {
    val options = listOf(EntryType.TASK to R.string.task, EntryType.EVENT to R.string.event)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = type == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                icon = {},
            ) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun DateAndTime(
    form: EditorForm,
    wasRepeating: Boolean,
    update: FormUpdate,
) {
    val nextDue = wasRepeating && form.type == EntryType.TASK
    FieldGroup {
        DateField(
            stringResource(if (nextDue) R.string.next_due_date else R.string.date),
            LocalDate.parse(form.date),
            { update { copy(date = it.toString()) } },
        )
        FieldDivider()
        ToggleRow(stringResource(R.string.all_day), form.allDay, "all-day") {
            update { copy(allDay = it) }
        }
        if (!form.allDay) Times(form, update)
    }
}

@Composable
private fun ColumnScope.Times(
    form: EditorForm,
    update: FormUpdate,
) {
    FieldDivider()
    TimeField(stringResource(R.string.start_time), LocalTime.parse(form.start)) {
        update { copy(start = it.toString()) }
    }
    FieldDivider()
    TimeField(stringResource(R.string.end_time), form.end?.let(LocalTime::parse)) {
        update { copy(end = it.toString()) }
    }
    if (form.end != null) {
        TextButton(
            onClick = { update { copy(end = null) } },
            modifier = Modifier.align(Alignment.End).padding(end = 8.dp),
        ) { Text(stringResource(R.string.clear_end_time)) }
    }
}

@Composable
private fun Repetition(
    form: EditorForm,
    update: FormUpdate,
) {
    FieldGroup {
        RepeatField(form.repeat) { repeat ->
            update { copy(unit = repeat?.unit, interval = repeat?.interval ?: 1) }
        }
        if (form.repeatingTask) {
            FieldDivider()
            Text(
                stringResource(R.string.next_date),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp),
            )
            RadioRow(
                stringResource(R.string.fixed_schedule),
                form.nextDateRule == NextDateRule.FIXED,
            ) { update { copy(rule = NextDateRule.FIXED) } }
            RadioRow(
                stringResource(R.string.after_completion),
                form.nextDateRule == NextDateRule.FROM_COMPLETION,
            ) { update { copy(rule = NextDateRule.FROM_COMPLETION) } }
        }
    }
}

@Composable
private fun Notification(
    form: EditorForm,
    update: FormUpdate,
) {
    FieldGroup {
        ToggleRow(stringResource(R.string.reminder), form.notify, "notify") {
            update { copy(notify = it) }
        }
        if (form.notify) {
            FieldDivider()
            TimeField(stringResource(R.string.reminder_time), form.alertTime) {
                update { copy(alert = it.toString()) }
            }
        }
    }
}

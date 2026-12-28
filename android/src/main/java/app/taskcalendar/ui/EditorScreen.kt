package app.taskcalendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.AppJson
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
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime

/** Everything typed into the form, saved so that rotating or reopening keeps it. */
@Serializable
private data class Form(
    val title: String,
    val type: EntryType,
    val date: String,
    val allDay: Boolean,
    val start: String,
    val end: String?,
    val unit: RepeatUnit?,
    val interval: Int,
    val rule: NextDateRule?,
    val notify: Boolean,
    val alert: String?,
    val notes: String,
) {
    val repeat: Repeat? get() = unit?.let { Repeat(it, interval) }
    val nextDateRule: NextDateRule get() = rule ?: defaultRule(repeat)
    val alertTime: LocalTime
        get() =
            alert?.let(LocalTime::parse)
                ?: if (allDay) DEFAULT_ALERT_TIME else LocalTime.parse(start)

    fun draft() =
        EntryDraft(
            title = title,
            type = type,
            date = LocalDate.parse(date),
            startTime = if (allDay) null else LocalTime.parse(start),
            endTime = if (allDay) null else end?.let(LocalTime::parse),
            repeat = repeat,
            rule =
                if (type == EntryType.TASK &&
                    repeat != null
                ) {
                    nextDateRule
                } else {
                    NextDateRule.FIXED
                },
            alertTime = if (notify) alertTime else null,
            notes = notes,
        )
}

private val formSaver =
    Saver<Form, String>(
        save = { AppJson.encodeToString(Form.serializer(), it) },
        restore = { AppJson.decodeFromString(Form.serializer(), it) },
    )

private fun formOf(
    entry: Entry?,
    records: List<Record>,
    initialDate: LocalDate,
    initialTime: LocalTime?,
) = Form(
    title = entry?.title.orEmpty(),
    type = entry?.type ?: EntryType.TASK,
    date = (entry?.let { shownDate(it, records) } ?: initialDate).toString(),
    allDay = entry?.startTime == null && initialTime == null,
    start = (entry?.startTime ?: initialTime ?: LocalTime.of(9, 0)).toString(),
    end = entry?.endTime?.toString(),
    unit = entry?.repeat?.unit,
    interval = entry?.repeat?.interval ?: 1,
    rule = entry?.takeIf { it.repeat != null }?.rule,
    notify = entry == null || entry.alertTime != null,
    alert = entry?.alertTime?.toString(),
    notes = entry?.notes.orEmpty(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    entry: Entry?,
    records: List<Record>,
    initialDate: LocalDate,
    initialTime: LocalTime? = null,
    onCancel: () -> Unit,
    onSave: (EntryDraft) -> Unit,
) {
    val original =
        rememberSaveable(saver = formSaver) { formOf(entry, records, initialDate, initialTime) }
    var form by rememberSaveable(stateSaver = formSaver) { mutableStateOf(original) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    val resources = LocalResources.current
    val task = form.type == EntryType.TASK
    val heading =
        when {
            entry == null -> if (task) R.string.new_task else R.string.new_event
            else -> if (task) R.string.edit_task else R.string.edit_event
        }

    fun close() {
        if (form == original) onCancel() else discarding = true
    }

    fun save() {
        val draft = form.draft()
        val problem = validate(draft)
        error = problem?.let { draftErrorText(resources, it) }
        if (problem == null) onSave(draft)
    }

    BackHandler { close() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(heading)) },
                navigationIcon = {
                    IconButton(onClick = ::close) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel))
                    }
                },
                actions = {
                    Button(onClick = ::save, modifier = Modifier.padding(end = 12.dp)) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Outside the scrolling part, so it is visible wherever the form is scrolled to.
            error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .testTag("editor"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = form.title,
                    onValueChange = { form = form.copy(title = it.take(MAX_TITLE)) },
                    label = { Text(stringResource(R.string.title)) },
                    textStyle = MaterialTheme.typography.titleLarge,
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                    modifier = Modifier.fillMaxWidth().testTag("title"),
                )
                TypeSelector(form.type) { form = form.copy(type = it) }
                Group {
                    DateField(
                        stringResource(
                            if (entry?.repeat != null &&
                                task
                            ) {
                                R.string.next_due_date
                            } else {
                                R.string.date
                            },
                        ),
                        LocalDate.parse(form.date),
                        { form = form.copy(date = it.toString()) },
                    )
                    Divider()
                    Toggle(stringResource(R.string.all_day), form.allDay, "all-day") {
                        form = form.copy(allDay = it)
                    }
                    if (!form.allDay) {
                        Divider()
                        TimeField(
                            stringResource(R.string.start_time),
                            LocalTime.parse(form.start),
                        ) {
                            form = form.copy(start = it.toString())
                        }
                        Divider()
                        TimeField(
                            stringResource(R.string.end_time),
                            form.end?.let(LocalTime::parse),
                        ) {
                            form = form.copy(end = it.toString())
                        }
                        if (form.end != null) {
                            TextButton(
                                onClick = { form = form.copy(end = null) },
                                modifier = Modifier.align(Alignment.End).padding(end = 8.dp),
                            ) { Text(stringResource(R.string.clear_end_time)) }
                        }
                    }
                }
                Group {
                    RepeatField(form.repeat) { repeat ->
                        form = form.copy(unit = repeat?.unit, interval = repeat?.interval ?: 1)
                    }
                    if (form.repeat != null && task) {
                        Divider()
                        Text(
                            stringResource(R.string.next_date),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp),
                        )
                        RadioRow(
                            stringResource(R.string.fixed_schedule),
                            form.nextDateRule == NextDateRule.FIXED,
                        ) {
                            form = form.copy(rule = NextDateRule.FIXED)
                        }
                        RadioRow(
                            stringResource(R.string.after_completion),
                            form.nextDateRule == NextDateRule.FROM_COMPLETION,
                        ) { form = form.copy(rule = NextDateRule.FROM_COMPLETION) }
                    }
                }
                Group {
                    Toggle(stringResource(R.string.reminder), form.notify, "notify") {
                        form = form.copy(notify = it)
                    }
                    if (form.notify) {
                        Divider()
                        TimeField(stringResource(R.string.reminder_time), form.alertTime) {
                            form = form.copy(alert = it.toString())
                        }
                    }
                }
                OutlinedTextField(
                    value = form.notes,
                    onValueChange = { form = form.copy(notes = it.take(MAX_NOTES)) },
                    label = { Text(stringResource(R.string.notes)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).testTag("notes"),
                )
            }
        }
    }

    if (discarding) {
        AlertDialog(
            onDismissRequest = { discarding = false },
            title = { Text(stringResource(R.string.unsaved_changes)) },
            // Scrolls when the text is large and the screen short.
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.unsaved_changes_message))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    discarding = false
                    onCancel()
                }) {
                    Text(stringResource(R.string.discard), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { discarding = false }) {
                    Text(stringResource(R.string.keep_editing))
                }
            },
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

/** Related fields on one rounded surface. */
@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(content = content)
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(
        Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
private fun Toggle(
    label: String,
    checked: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp)
            .testTag("switch-$tag"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun RadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

private enum class RepeatChoice { NONE, DAY, WEEK, MONTH, YEAR, CUSTOM }

private fun choiceOf(repeat: Repeat?): RepeatChoice =
    when {
        repeat == null -> RepeatChoice.NONE
        repeat.interval != 1 -> RepeatChoice.CUSTOM
        else -> RepeatChoice.valueOf(repeat.unit.name)
    }

private val unitNames =
    listOf(
        RepeatUnit.DAY to R.string.days,
        RepeatUnit.WEEK to R.string.weeks,
        RepeatUnit.MONTH to R.string.months,
        RepeatUnit.YEAR to R.string.years,
    )

/** The repeat row and its dialog: the common choices, or a custom interval. */
@Composable
private fun RepeatField(
    repeat: Repeat?,
    onChange: (Repeat?) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var choice by rememberSaveable { mutableStateOf(RepeatChoice.NONE) }
    var interval by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(RepeatUnit.MONTH) }
    val resources = LocalResources.current

    ValueRow(
        stringResource(R.string.repeat),
        repeatSummary(resources, repeat),
        onClick = {
            choice = choiceOf(repeat)
            interval = (repeat?.interval ?: 2).toString()
            unit = repeat?.unit ?: RepeatUnit.MONTH
            open = true
        },
        modifier = Modifier.testTag("repeat"),
    )
    if (!open) return

    val choices =
        listOf(
            RepeatChoice.NONE to R.string.never,
            RepeatChoice.DAY to R.string.every_day,
            RepeatChoice.WEEK to R.string.every_week,
            RepeatChoice.MONTH to R.string.every_month,
            RepeatChoice.YEAR to R.string.every_year,
            RepeatChoice.CUSTOM to R.string.custom,
        )
    TypingDialog(
        onDismiss = { open = false },
        title = stringResource(R.string.repeat),
        text = {
            Column {
                choices.forEach { (value, label) ->
                    RadioRow(stringResource(label), choice == value) { choice = value }
                }
                if (choice == RepeatChoice.CUSTOM) {
                    OutlinedTextField(
                        value = interval,
                        onValueChange = { text -> interval = text.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.interval)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .then(inViewWhileTyping())
                                .testTag("interval"),
                    )
                    unitNames.forEach { (value, label) ->
                        RadioRow(stringResource(label), unit == value) { unit = value }
                    }
                }
            }
        },
        confirmButton = {
            val count = interval.toIntOrNull() ?: 0
            TextButton(
                enabled = choice != RepeatChoice.CUSTOM || count in 1..999,
                onClick = {
                    onChange(
                        when (choice) {
                            RepeatChoice.NONE -> null
                            RepeatChoice.CUSTOM -> Repeat(unit, count)
                            else -> Repeat(RepeatUnit.valueOf(choice.name), 1)
                        },
                    )
                    open = false
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) }
        },
    )
}

package app.taskcalendar.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Record
import app.taskcalendar.core.validate
import java.time.LocalDate
import java.time.LocalTime

@StringRes
private fun heading(
    new: Boolean,
    type: EntryType,
): Int {
    val task = type == EntryType.TASK
    return if (new) {
        if (task) R.string.new_task else R.string.new_event
    } else {
        if (task) R.string.edit_task else R.string.edit_event
    }
}

/**
 * What the form starts from: the item being edited with its history, or the date and time of a
 * new one.
 */
@Immutable
data class EditorStart(
    val entry: Entry?,
    val records: List<Record>,
    val date: LocalDate,
    val time: LocalTime? = null,
)

@Composable
fun EditorScreen(
    start: EditorStart,
    onCancel: () -> Unit,
    onSave: (EntryDraft) -> Unit,
) {
    val (entry, records, date, time) = start
    val original = rememberSaveable(saver = formSaver) { formOf(entry, records, date, time) }
    var form by rememberSaveable(stateSaver = formSaver) { mutableStateOf(original) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    val resources = LocalResources.current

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
        topBar = { EditorBar(heading(entry == null, form.type), ::close, ::save) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Outside the scrolling part, so it is visible wherever the form is scrolled to.
            error?.let { ErrorLine(it) }
            EditorFields(form, entry?.repeat != null) { change -> form = form.change() }
        }
    }

    if (discarding) {
        ConfirmDialog(
            ConfirmText(
                title = R.string.unsaved_changes,
                message = R.string.unsaved_changes_message,
                confirm = R.string.discard,
                dismiss = R.string.keep_editing,
            ),
            onDismiss = { discarding = false },
            onConfirm = {
                discarding = false
                onCancel()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorBar(
    @StringRes title: Int,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(title)) },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel))
            }
        },
        actions = {
            Button(onClick = onSave, modifier = Modifier.padding(end = 12.dp)) {
                Text(stringResource(R.string.save))
            }
        },
    )
}

@Composable
private fun ErrorLine(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

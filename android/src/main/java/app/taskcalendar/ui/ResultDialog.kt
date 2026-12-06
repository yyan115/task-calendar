package app.taskcalendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.Action
import app.taskcalendar.core.MAX_REMARK
import app.taskcalendar.core.Record
import java.time.LocalDate

/** The occurrence a result dialog is for. */
data class ResultTarget(val entryId: String, val dueDate: LocalDate, val action: Action) {
    fun encode() = "$entryId|$dueDate|${action.name}"

    companion object {
        fun decode(text: String): ResultTarget {
            val (id, date, action) = text.split('|')
            return ResultTarget(id, LocalDate.parse(date), Action.valueOf(action))
        }
    }
}

/** Done or skipped, with the date and an optional remark. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultDialog(
    title: String,
    target: ResultTarget,
    record: Record?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Action, LocalDate, String) -> Unit,
    onRemove: () -> Unit,
) {
    var action by rememberSaveable(target.encode()) { mutableStateOf(record?.action ?: target.action) }
    var actedDate by rememberSaveable(target.encode()) { mutableStateOf((record?.actedDate ?: today).toString()) }
    var remark by rememberSaveable(target.encode()) { mutableStateOf(record?.remark.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.safeDrawingPadding(),
        // A typed remark is not thrown away by a touch outside the dialog.
        properties = typingDialog(dismissOnClickOutside = remark == record?.remark.orEmpty()),
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.due_on, shortDate(target.dueDate, today)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val options = listOf(Action.DONE to R.string.done, Action.SKIPPED to R.string.skipped)
                    options.forEachIndexed { index, (value, label) ->
                        SegmentedButton(
                            selected = action == value,
                            onClick = { action = value },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                            icon = {},
                        ) { Text(stringResource(label)) }
                    }
                }
                DateField(
                    stringResource(R.string.completion_date),
                    LocalDate.parse(actedDate),
                    { actedDate = it.toString() },
                    latest = today,
                )
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it.take(MAX_REMARK) },
                    label = { Text(stringResource(R.string.remark)) },
                    modifier = Modifier.fillMaxWidth().testTag("remark"),
                )
                if (record != null) {
                    TextButton(onClick = onRemove, modifier = Modifier.padding(top = 4.dp)) {
                        Text(stringResource(R.string.remove_from_history), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(action, LocalDate.parse(actedDate), remark) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

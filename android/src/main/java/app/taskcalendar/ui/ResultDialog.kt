package app.taskcalendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import java.time.LocalDate

/** Done or skipped, with the date and an optional remark. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultDialog(
    content: ResultContent,
    onDismiss: () -> Unit,
    onSave: (Action, LocalDate, String) -> Unit,
    onRemove: () -> Unit,
) {
    val (title, target, record, today) = content
    var action by rememberSaveable(target.encode()) {
        mutableStateOf(if (record == null) target.action else record.action)
    }
    var actedDate by rememberSaveable(target.encode()) {
        mutableStateOf((if (record == null) today else record.actedDate).toString())
    }
    var remark by rememberSaveable(target.encode()) { mutableStateOf(record?.remark.orEmpty()) }
    TypingDialog(
        onDismiss = onDismiss,
        // A typed remark is not thrown away by a touch outside the dialog.
        dismissOnClickOutside = remark == record?.remark.orEmpty(),
        title = title,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.due_on, shortDate(target.dueDate, today)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ActionChoice(action) { action = it }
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
                    modifier = Modifier.fillMaxWidth().inViewWhileTyping().testTag("remark"),
                )
                if (record != null) {
                    TextButton(onClick = onRemove, modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            stringResource(R.string.remove_from_history),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        buttons =
            DialogButtons(
                confirm = {
                    TextButton(onClick = { onSave(action, LocalDate.parse(actedDate), remark) }) {
                        Text(stringResource(R.string.save))
                    }
                },
                dismiss = {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                },
            ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionChoice(
    action: Action,
    onChange: (Action) -> Unit,
) {
    val options = listOf(Action.DONE to R.string.done, Action.SKIPPED to R.string.skipped)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = action == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                icon = {},
            ) { Text(stringResource(label)) }
        }
    }
}

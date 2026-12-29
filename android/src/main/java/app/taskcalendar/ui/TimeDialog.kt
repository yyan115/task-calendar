package app.taskcalendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import java.time.LocalTime

private const val HALF_DAY = 12
private const val FIELD_DIGITS = 2
private val dayHours = 0..23
private val halfDayHours = 1..HALF_DAY
private val minutes = 0..59

private fun twoDigits(number: Int): String = number.toString().padStart(FIELD_DIGITS, '0')

/** The hour as the field shows it. */
private fun typedHour(
    hour: Int,
    twentyFour: Boolean,
): String =
    if (twentyFour) {
        twoDigits(hour)
    } else {
        ((hour % HALF_DAY).takeIf { it > 0 } ?: HALF_DAY).toString()
    }

/** The time that was typed, or null when it is not one. */
private fun timeOf(
    hour: String,
    minute: String,
    twentyFour: Boolean,
    afternoon: Boolean,
): LocalTime? {
    val h = hour.toIntOrNull()?.takeIf { it in (if (twentyFour) dayHours else halfDayHours) }
    // Only digits can be typed, so no minute is below zero.
    val m = minute.toIntOrNull()?.takeIf { it <= minutes.last }
    if (h == null || m == null) return null
    val shift = if (afternoon) HALF_DAY else 0
    return LocalTime.of(if (twentyFour) h else h % HALF_DAY + shift, m)
}

/** The two numbers being typed and whether the time is past noon. */
private class TypedTime(
    val hour: TextFieldValue,
    val minute: TextFieldValue,
    val afternoon: Boolean,
    val invalid: Boolean,
)

/** What typing changes. */
private class TimeChanges(
    val hour: (TextFieldValue) -> Unit,
    val minute: (TextFieldValue) -> Unit,
    val afternoon: (Boolean) -> Unit,
    val pick: () -> Unit,
)

/**
 * A time typed as hour and minute, with before or after noon on a twelve hour clock. Typed because
 * the numbers of a clock face, and the AM and PM buttons of the system field, are smaller than a
 * finger.
 */
@Composable
internal fun TimeDialog(
    title: String,
    time: LocalTime,
    onPick: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val twentyFour = Display.use24Hours
    var hour by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(typedHour(time.hour, twentyFour)))
    }
    var minute by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(twoDigits(time.minute)))
    }
    var afternoon by rememberSaveable { mutableStateOf(time.hour >= HALF_DAY) }
    var invalid by rememberSaveable { mutableStateOf(false) }

    fun pick() {
        val typed = timeOf(hour.text, minute.text, twentyFour, afternoon)
        invalid = typed == null
        typed?.let(onPick)
    }

    val typed = TypedTime(hour, minute, afternoon, invalid)
    val changes = TimeChanges({ hour = it }, { minute = it }, { afternoon = it }, ::pick)
    TypingDialog(
        onDismiss = onDismiss,
        title = title,
        buttons =
            DialogButtons(
                confirm = { TextButton(onClick = ::pick) { Text(stringResource(R.string.ok)) } },
                dismiss = {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                },
            ),
        content = { TimeInputs(typed, changes, twentyFour) },
    )
}

@Composable
private fun TimeInputs(
    typed: TypedTime,
    changes: TimeChanges,
    twentyFour: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberField(
                typed.hour,
                changes.hour,
                NumberKind(R.string.hour, ImeAction.Next, typed.invalid),
                changes.pick,
                Modifier.weight(1f),
            )
            Text(":", style = MaterialTheme.typography.headlineSmall)
            NumberField(
                typed.minute,
                changes.minute,
                NumberKind(R.string.minute, ImeAction.Done, typed.invalid),
                changes.pick,
                Modifier.weight(1f),
            )
        }
        if (!twentyFour) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false, true).forEach { pm ->
                    FilterChip(
                        selected = typed.afternoon == pm,
                        onClick = { changes.afternoon(pm) },
                        label = { Text(periodName(pm)) },
                    )
                }
            }
        }
    }
}

private class NumberKind(
    val label: Int,
    val action: ImeAction,
    val invalid: Boolean,
)

/** Up to two digits. Taking the focus selects them, so that typing replaces the number. */
@Composable
private fun NumberField(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    kind: NumberKind,
    pick: () -> Unit,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            if (next.text.length <= 2 && next.text.all(Char::isDigit)) onChange(next)
        },
        label = { Text(stringResource(kind.label)) },
        isError = kind.invalid,
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall,
        keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = kind.action),
        keyboardActions = KeyboardActions(onDone = { pick() }),
        modifier =
            modifier.onFocusChanged {
                if (it.isFocused) onChange(value.copy(selection = TextRange(0, value.text.length)))
            },
    )
}

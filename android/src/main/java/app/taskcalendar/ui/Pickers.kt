package app.taskcalendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.taskcalendar.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * A labelled value. Tapping anywhere on the row opens its picker. The value moves below the label
 * when both do not fit on one line, as with large text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ValueRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Large pickers need room. Small and short screens, and large text, get the typed form. */
@Composable
private fun compactPickers(): Boolean {
    val density = LocalDensity.current
    val height =
        with(density) {
            LocalWindowInfo.current.containerSize.height
                .toDp()
        }
    val width =
        with(density) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    return height < 640.dp || width < 400.dp || density.fontScale > 1.15f
}

@Composable
fun DateField(
    label: String,
    date: LocalDate,
    onChange: (LocalDate) -> Unit,
    latest: LocalDate? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ValueRow(label, shortDate(date), onClick = { open = true })
    if (open) {
        DateDialog(
            date = date,
            onPick = {
                onChange(if (latest != null && it > latest) latest else it)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

/** The system date picker, in a dialog that keeps clear of the keyboard and the system bars. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(
    date: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis =
                date
                    .atStartOfDay()
                    .toInstant(ZoneOffset.UTC)
                    .toEpochMilli(),
            initialDisplayMode = if (compactPickers()) DisplayMode.Input else DisplayMode.Picker,
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.safeDrawingPadding(),
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                    ?: onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) { DatePicker(state) }
    }
}

@Composable
fun TimeField(
    label: String,
    time: LocalTime?,
    onChange: (LocalTime) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ValueRow(
        label,
        time?.let(::shortTime) ?: stringResource(R.string.none),
        onClick = { open = true },
    )
    if (open) {
        TimeDialog(
            title = label,
            time = time ?: LocalTime.of(9, 0),
            onPick = {
                onChange(it)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

/**
 * A time typed as hour and minute, with before or after noon on a twelve hour clock. Typed because
 * the numbers of a clock face, and the AM and PM buttons of the system field, are smaller than a finger.
 */
@Composable
private fun TimeDialog(
    title: String,
    time: LocalTime,
    onPick: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val twentyFour = Display.use24Hours
    val firstHour =
        if (twentyFour) {
            "%02d".format(time.hour)
        } else {
            (
                (time.hour % 12).takeIf {
                    it > 0
                }
                    ?: 12
            ).toString()
        }
    var hour by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(firstHour))
    }
    var minute by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue("%02d".format(time.minute)))
    }
    var afternoon by rememberSaveable { mutableStateOf(time.hour >= 12) }
    var invalid by rememberSaveable { mutableStateOf(false) }

    fun pick() {
        val h = hour.text.toIntOrNull()
        val m = minute.text.toIntOrNull()
        val hours = if (twentyFour) 0..23 else 1..12
        if (h == null || m == null || h !in hours || m !in 0..59) {
            invalid = true
        } else {
            onPick(LocalTime.of(if (twentyFour) h else h % 12 + if (afternoon) 12 else 0, m))
        }
    }

    TypingDialog(
        onDismiss = onDismiss,
        title = title,
        confirmButton = { TextButton(onClick = ::pick) { Text(stringResource(R.string.ok)) } },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberField(
                        hour,
                        { hour = it },
                        R.string.hour,
                        ImeAction.Next,
                        invalid,
                        ::pick,
                        Modifier.weight(1f),
                    )
                    Text(":", style = MaterialTheme.typography.headlineSmall)
                    NumberField(
                        minute,
                        { minute = it },
                        R.string.minute,
                        ImeAction.Done,
                        invalid,
                        ::pick,
                        Modifier.weight(1f),
                    )
                }
                if (!twentyFour) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false, true).forEach { pm ->
                            FilterChip(
                                selected = afternoon == pm,
                                onClick = { afternoon = pm },
                                label = { Text(periodName(pm)) },
                            )
                        }
                    }
                }
            }
        },
    )
}

/** Up to two digits. Taking the focus selects them, so that typing replaces the number. */
@Composable
private fun NumberField(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    label: Int,
    action: ImeAction,
    invalid: Boolean,
    pick: () -> Unit,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            if (next.text.length <= 2 && next.text.all(Char::isDigit)) onChange(next)
        },
        label = { Text(stringResource(label)) },
        isError = invalid,
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = action),
        keyboardActions = KeyboardActions(onDone = { pick() }),
        modifier =
            modifier.onFocusChanged {
                if (it.isFocused) onChange(value.copy(selection = TextRange(0, value.text.length)))
            },
    )
}

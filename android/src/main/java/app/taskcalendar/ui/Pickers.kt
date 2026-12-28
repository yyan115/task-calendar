package app.taskcalendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

private val RoomyHeight = 640.dp
private val RoomyWidth = 400.dp
private const val ROOMY_TEXT_SCALE = 1.15f

/** The time that the picker offers when none is set. */
private val OfferedTime: LocalTime = LocalTime.of(9, 0)

/** Large pickers need room. Small and short screens, and large text, get the typed form. */
@Composable
private fun compactPickers(): Boolean {
    val density = LocalDensity.current
    val size = LocalWindowInfo.current.containerSize
    val height = with(density) { size.height.toDp() }
    val width = with(density) { size.width.toDp() }
    return height < RoomyHeight || width < RoomyWidth || density.fontScale > ROOMY_TEXT_SCALE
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
            time = time ?: OfferedTime,
            onPick = {
                onChange(it)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

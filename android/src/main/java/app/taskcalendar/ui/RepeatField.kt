package app.taskcalendar.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.taskcalendar.R
import app.taskcalendar.core.MAX_INTERVAL
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit

/** The interval first offered for a custom repeat. */
private const val CUSTOM_INTERVAL = 2

private enum class RepeatChoice { NONE, DAY, WEEK, MONTH, YEAR, CUSTOM }

private fun choiceOf(repeat: Repeat?): RepeatChoice =
    when {
        repeat == null -> RepeatChoice.NONE
        repeat.interval != 1 -> RepeatChoice.CUSTOM
        else -> RepeatChoice.valueOf(repeat.unit.name)
    }

private fun repeatOf(
    choice: RepeatChoice,
    unit: RepeatUnit,
    interval: Int,
): Repeat? =
    when (choice) {
        RepeatChoice.NONE -> {
            null
        }

        RepeatChoice.CUSTOM -> {
            Repeat(unit, interval)
        }

        RepeatChoice.DAY, RepeatChoice.WEEK, RepeatChoice.MONTH, RepeatChoice.YEAR -> {
            Repeat(RepeatUnit.valueOf(choice.name), 1)
        }
    }

private val choiceNames =
    listOf(
        RepeatChoice.NONE to R.string.never,
        RepeatChoice.DAY to R.string.every_day,
        RepeatChoice.WEEK to R.string.every_week,
        RepeatChoice.MONTH to R.string.every_month,
        RepeatChoice.YEAR to R.string.every_year,
        RepeatChoice.CUSTOM to R.string.custom,
    )

private val unitNames =
    listOf(
        RepeatUnit.DAY to R.string.days,
        RepeatUnit.WEEK to R.string.weeks,
        RepeatUnit.MONTH to R.string.months,
        RepeatUnit.YEAR to R.string.years,
    )

/** The repeat row and its dialog: the common choices, or a custom interval. */
@Composable
internal fun RepeatField(
    repeat: Repeat?,
    onChange: (Repeat?) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ValueRow(
        stringResource(R.string.repeat),
        repeatSummary(LocalResources.current, repeat),
        onClick = { open = true },
        modifier = Modifier.testTag("repeat"),
    )
    if (open) RepeatDialog(repeat, onDismiss = { open = false }, onChange = onChange)
}

@Composable
private fun RepeatDialog(
    repeat: Repeat?,
    onDismiss: () -> Unit,
    onChange: (Repeat?) -> Unit,
) {
    var choice by rememberSaveable { mutableStateOf(choiceOf(repeat)) }
    var interval by rememberSaveable {
        mutableStateOf((repeat?.interval ?: CUSTOM_INTERVAL).toString())
    }
    var unit by rememberSaveable { mutableStateOf(repeat?.unit ?: RepeatUnit.MONTH) }
    val count = interval.toIntOrNull() ?: 0

    TypingDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.repeat),
        content = {
            Column {
                choiceNames.forEach { (value, label) ->
                    RadioRow(stringResource(label), choice == value) { choice = value }
                }
                if (choice == RepeatChoice.CUSTOM) {
                    IntervalField(interval) { interval = it }
                    unitNames.forEach { (value, label) ->
                        RadioRow(stringResource(label), unit == value) { unit = value }
                    }
                }
            }
        },
        buttons =
            DialogButtons(
                confirm = {
                    TextButton(
                        enabled = choice != RepeatChoice.CUSTOM || count in 1..MAX_INTERVAL,
                        onClick = {
                            onChange(repeatOf(choice, unit, count))
                            onDismiss()
                        },
                    ) { Text(stringResource(R.string.ok)) }
                },
                dismiss = {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                },
            ),
    )
}

@Composable
private fun IntervalField(
    interval: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = interval,
        onValueChange = { text ->
            onChange(text.filter(Char::isDigit).take(MAX_INTERVAL.toString().length))
        },
        label = { Text(stringResource(R.string.interval)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().inViewWhileTyping().testTag("interval"),
    )
}

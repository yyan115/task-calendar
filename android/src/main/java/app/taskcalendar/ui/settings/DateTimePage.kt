package app.taskcalendar.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.data.Formats
import app.taskcalendar.data.TimeFormat
import app.taskcalendar.data.WeekStart
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.components.ChoiceRow
import app.taskcalendar.ui.components.GroupLabel
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup
import java.time.DayOfWeek
import java.time.format.TextStyle

private fun dayOf(start: WeekStart): DayOfWeek? =
    when (start) {
        WeekStart.SYSTEM -> null
        WeekStart.MONDAY -> DayOfWeek.MONDAY
        WeekStart.SUNDAY -> DayOfWeek.SUNDAY
        WeekStart.SATURDAY -> DayOfWeek.SATURDAY
    }

private fun dayName(day: DayOfWeek) = day.getDisplayName(TextStyle.FULL_STANDALONE, Display.locale)

/** The line under "Date and time" in the list of settings. */
@Composable
fun dateTimeSummary(formats: Formats): String {
    val time = stringResource(if (Display.use24Hours) R.string.format_24 else R.string.format_12)
    return stringResource(R.string.date_time_summary, time, dayName(Display.firstDay))
}

@Composable
fun DateTimePage(
    formats: Formats,
    onChange: (Formats) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeFormatChoice(formats.time) { onChange(formats.copy(time = it)) }
        WeekStartChoice(formats.weekStart) { onChange(formats.copy(weekStart = it)) }
    }
}

@StringRes
private fun formatName(format: TimeFormat): Int =
    when (format) {
        TimeFormat.SYSTEM -> R.string.format_system
        TimeFormat.H12 -> R.string.format_12
        TimeFormat.H24 -> R.string.format_24
    }

@Composable
private fun TimeFormatChoice(
    chosen: TimeFormat,
    onChoose: (TimeFormat) -> Unit,
) {
    val follows = stringResource(R.string.follows_phone)
    GroupLabel(stringResource(R.string.time_format))
    RowGroup(Modifier.testTag("time-format")) {
        val options = TimeFormat.entries
        options.forEachIndexed { index, option ->
            ChoiceRow(
                title = stringResource(formatName(option)),
                subtitle = follows.takeIf { option == TimeFormat.SYSTEM },
                selected = chosen == option,
                onClick = { onChoose(option) },
                modifier = Modifier.testTag("time-${option.code}"),
            )
            if (index < options.lastIndex) RowDivider()
        }
    }
}

@Composable
private fun WeekStartChoice(
    chosen: WeekStart,
    onChoose: (WeekStart) -> Unit,
) {
    val system = stringResource(R.string.format_system)
    val follows = stringResource(R.string.follows_phone)
    GroupLabel(stringResource(R.string.week_start))
    RowGroup(Modifier.testTag("week-start")) {
        val options = WeekStart.entries
        options.forEachIndexed { index, option ->
            val day = dayOf(option)
            ChoiceRow(
                title = day?.let(::dayName) ?: system,
                subtitle = follows.takeIf { day == null },
                selected = chosen == option,
                onClick = { onChoose(option) },
                modifier = Modifier.testTag("week-${option.code}"),
            )
            if (index < options.lastIndex) RowDivider()
        }
    }
}

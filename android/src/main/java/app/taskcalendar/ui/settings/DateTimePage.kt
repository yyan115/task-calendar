package app.taskcalendar.ui.settings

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
        GroupLabel(stringResource(R.string.time_format))
        RowGroup(Modifier.testTag("time-format")) {
            val options = TimeFormat.entries
            options.forEachIndexed { index, option ->
                ChoiceRow(
                    title =
                        stringResource(
                            when (option) {
                                TimeFormat.SYSTEM -> R.string.format_system
                                TimeFormat.H12 -> R.string.format_12
                                TimeFormat.H24 -> R.string.format_24
                            },
                        ),
                    subtitle =
                        if (option ==
                            TimeFormat.SYSTEM
                        ) {
                            stringResource(R.string.follows_phone)
                        } else {
                            null
                        },
                    selected = formats.time == option,
                    onClick = { onChange(formats.copy(time = option)) },
                    modifier = Modifier.testTag("time-${option.code}"),
                )
                if (index < options.lastIndex) RowDivider()
            }
        }
        GroupLabel(stringResource(R.string.week_start))
        RowGroup(Modifier.testTag("week-start")) {
            val options = WeekStart.entries
            options.forEachIndexed { index, option ->
                val day = dayOf(option)
                ChoiceRow(
                    title =
                        if (day ==
                            null
                        ) {
                            stringResource(R.string.format_system)
                        } else {
                            dayName(day)
                        },
                    subtitle =
                        if (day ==
                            null
                        ) {
                            stringResource(R.string.follows_phone)
                        } else {
                            null
                        },
                    selected = formats.weekStart == option,
                    onClick = { onChange(formats.copy(weekStart = option)) },
                    modifier = Modifier.testTag("week-${option.code}"),
                )
                if (index < options.lastIndex) RowDivider()
            }
        }
    }
}

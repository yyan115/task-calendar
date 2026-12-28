package app.taskcalendar.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.ui.DateDialog
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.theme.LocalItemTones
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle

private const val FIRST_YEAR = 1900
private const val LAST_YEAR = 2200

/** Above this font scale, two months in a row instead of three. */
private const val TWO_COLUMN_SCALE = 1.5f
private const val COLUMNS = 3
private const val LARGE_TEXT_COLUMNS = 2

/** A year and its twelve months, to jump to one in a single tap, and a way to go to a date. */
@Composable
fun MonthPicker(
    current: YearMonth,
    today: LocalDate,
    onPick: (YearMonth) -> Unit,
    onDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var year by rememberSaveable { mutableIntStateOf(current.year) }
    var dating by rememberSaveable { mutableStateOf(false) }
    if (dating) {
        DateDialog(date = current.atDay(1), onPick = onDate, onDismiss = { dating = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { dating = true }, modifier = Modifier.testTag("go-to-date")) {
                Text(stringResource(R.string.go_to_date))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
        text = {
            // Scrolls on short screens, such as a phone on its side.
            Column(
                Modifier.verticalScroll(rememberScrollState()).testTag("month-picker"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YearRow(year) { year = it }
                Months(year, current, YearMonth.from(today), onPick)
            }
        },
    )
}

@Composable
private fun YearRow(
    year: Int,
    onYear: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { if (year > FIRST_YEAR) onYear(year - 1) }) {
            Icon(
                painterResource(R.drawable.ic_chevron_left),
                stringResource(R.string.previous_year),
            )
        }
        Text(
            year.toString(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).testTag("picker-year"),
        )
        IconButton(onClick = { if (year < LAST_YEAR) onYear(year + 1) }) {
            Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_year))
        }
    }
}

@Composable
private fun Months(
    year: Int,
    current: YearMonth,
    now: YearMonth,
    onPick: (YearMonth) -> Unit,
) {
    // Two months in a row when large text would not fit three.
    val large = LocalDensity.current.fontScale > TWO_COLUMN_SCALE
    Month.entries.chunked(if (large) LARGE_TEXT_COLUMNS else COLUMNS).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { month ->
                val target = YearMonth.of(year, month)
                MonthButton(
                    target,
                    chosen = target == current,
                    thisMonth = target == now,
                    onClick = { onPick(target) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MonthButton(
    month: YearMonth,
    chosen: Boolean,
    thisMonth: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val mark = BorderStroke(2.dp, LocalItemTones.current.today.container)
    Surface(
        onClick = onClick,
        color = if (chosen) colors.primaryContainer else colors.surfaceContainerHighest,
        contentColor = if (chosen) colors.onPrimaryContainer else colors.onSurface,
        shape = MaterialTheme.shapes.medium,
        border = mark.takeIf { thisMonth },
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .semantics { selected = chosen }
                .testTag("month-${month.monthValue}"),
    ) {
        Text(
            month.month.getDisplayName(TextStyle.SHORT_STANDALONE, Display.locale),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
        )
    }
}

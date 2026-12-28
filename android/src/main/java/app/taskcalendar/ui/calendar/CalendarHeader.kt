package app.taskcalendar.ui.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.taskcalendar.R
import app.taskcalendar.data.CalendarView
import app.taskcalendar.ui.components.AppMenuItem
import java.time.LocalDate

private fun icon(view: CalendarView) =
    when (view) {
        CalendarView.MONTH -> R.drawable.ic_view_month
        CalendarView.WEEK -> R.drawable.ic_view_week
        CalendarView.DAY -> R.drawable.ic_view_day
    }

private fun name(view: CalendarView) =
    when (view) {
        CalendarView.MONTH -> R.string.view_month
        CalendarView.WEEK -> R.string.view_week
        CalendarView.DAY -> R.string.view_day
    }

/** What the header shows. [titles] run from the longest to the shortest. */
@Immutable
data class HeaderState(
    val titles: List<String>,
    val view: CalendarView,
    val showToday: Boolean,
    val today: LocalDate,
)

/** What the buttons of the header do. */
@Immutable
data class HeaderActions(
    val onTitle: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onToday: () -> Unit,
    val onView: (CalendarView) -> Unit,
)

/**
 * The title of what is shown, which opens the picker, then the buttons. The longest title that
 * shares the line with the buttons is shown. With large text, when none does, the buttons move
 * below it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarHeader(
    state: HeaderState,
    actions: HeaderActions,
) {
    val (titles, view, showToday, today) = state
    val (onTitle, onPrevious, onNext, onToday, onView) = actions
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.titleLarge
        val buttons = if (showToday) 4 else 3
        // What the padding, the buttons and the arrow after the title leave for the title.
        val room =
            with(LocalDensity.current) { (maxWidth - 20.dp - 48.dp * buttons - 24.dp).roundToPx() }
        val title =
            titles.firstOrNull { measurer.measure(it, style).size.width <= room } ?: titles.last()
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.choose_date),
                        onClick = onTitle,
                    ).semantics { heading() }
                    .testTag("month-title"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The arrow keeps its place when a long title takes two lines.
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    painterResource(R.drawable.ic_expand_more),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPrevious) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_left),
                        stringResource(previousLabel(view)),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_right),
                        stringResource(nextLabel(view)),
                    )
                }
                if (showToday) TodayButton(today, onToday)
                ViewMenu(view, onView)
            }
        }
    }
}

private fun previousLabel(view: CalendarView) =
    when (view) {
        CalendarView.MONTH -> R.string.previous_month
        CalendarView.WEEK -> R.string.previous_week
        CalendarView.DAY -> R.string.previous_day
    }

private fun nextLabel(view: CalendarView) =
    when (view) {
        CalendarView.MONTH -> R.string.next_month
        CalendarView.WEEK -> R.string.next_week
        CalendarView.DAY -> R.string.next_day
    }

/** A small calendar with the number of today in it. */
@Composable
private fun TodayButton(
    today: LocalDate,
    onClick: () -> Unit,
) {
    val description = stringResource(R.string.today)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val color = LocalContentColor.current
        Canvas(Modifier.size(24.dp)) {
            val stroke = 2.dp.toPx()
            drawRoundRect(
                color,
                topLeft = Offset(2.dp.toPx(), 4.dp.toPx()),
                size = Size(20.dp.toPx(), 18.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(stroke),
            )
            drawLine(
                color,
                Offset(2.dp.toPx(), 9.dp.toPx()),
                Offset(22.dp.toPx(), 9.dp.toPx()),
                stroke,
            )
            drawLine(
                color,
                Offset(7.dp.toPx(), 2.dp.toPx()),
                Offset(7.dp.toPx(), 6.dp.toPx()),
                stroke,
                StrokeCap.Round,
            )
            drawLine(
                color,
                Offset(17.dp.toPx(), 2.dp.toPx()),
                Offset(17.dp.toPx(), 6.dp.toPx()),
                stroke,
                StrokeCap.Round,
            )
        }
        Text(
            today.dayOfMonth.toString(),
            style =
                MaterialTheme.typography.labelSmall
                    .copy(fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun ViewMenu(
    view: CalendarView,
    onView: (CalendarView) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("view-menu")) {
            Icon(painterResource(icon(view)), stringResource(R.string.change_view))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CalendarView.entries.forEach { option ->
                AppMenuItem(
                    text = stringResource(name(option)),
                    icon = icon(option),
                    selected = option == view,
                    onClick = {
                        open = false
                        onView(option)
                    },
                    modifier = Modifier.testTag("view-${option.code}"),
                )
            }
        }
    }
}

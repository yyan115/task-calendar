package app.taskcalendar.ui.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.taskcalendar.data.CalendarData
import app.taskcalendar.data.CalendarView
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Above this font scale, the month and weekday names are abbreviated so that they fit. */
internal const val LARGE_TEXT = 1.25f

/**
 * What the calendar shows. [anchor] is a day inside what is shown, and moving to another month,
 * week or day changes it. [selected] is the day whose list is open.
 */
@Immutable
data class CalendarState(
    val data: CalendarData,
    val today: LocalDate,
    val anchor: LocalDate,
    val selected: LocalDate,
    val view: CalendarView,
)

/** What the person can do in the calendar. */
@Immutable
data class CalendarActions(
    val onView: (CalendarView) -> Unit,
    val onAnchor: (LocalDate) -> Unit,
    val onDay: (LocalDate) -> Unit,
    val onOpen: (String) -> Unit,
    val onAddAt: (LocalDate, LocalTime) -> Unit,
)

/**
 * The calendar in one of its views. [addSpace] is the room that scrolling content keeps free at its
 * end for the add button, and zero without the button.
 */
@Composable
fun CalendarScreen(
    state: CalendarState,
    actions: CalendarActions,
    addSpace: Dp,
    modifier: Modifier = Modifier,
) {
    val (_, today, anchor, _, view) = state
    val onAnchor = actions.onAnchor
    var picking by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        CalendarHeader(
            HeaderState(view.titles(anchor, today), view, view.isAway(anchor, today), today),
            HeaderActions(
                onTitle = { picking = true },
                onPrevious = { onAnchor(view.step(anchor, -1)) },
                onNext = { onAnchor(view.step(anchor, 1)) },
                onToday = { onAnchor(today) },
                onView = actions.onView,
            ),
        )
        when (view) {
            CalendarView.MONTH -> {
                val large = LocalDensity.current.fontScale > LARGE_TEXT
                MonthPager(state, actions, large, addSpace)
            }

            CalendarView.WEEK, CalendarView.DAY -> {
                TimePager(state, actions, addSpace)
            }
        }
    }

    if (picking) {
        MonthPicker(
            current = YearMonth.from(anchor),
            today = today,
            onPick = { month ->
                picking = false
                onAnchor(anchor.inMonth(month))
            },
            onDate = {
                picking = false
                onAnchor(it)
            },
            onDismiss = { picking = false },
        )
    }
}

package app.taskcalendar.ui.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
 * The calendar in one of its views. [anchor] is a day inside what is shown, and moving to another
 * month, week or day changes it. [selected] is the day whose list is open.
 */
@Composable
fun CalendarScreen(
    data: CalendarData,
    today: LocalDate,
    anchor: LocalDate,
    selected: LocalDate,
    view: CalendarView,
    onView: (CalendarView) -> Unit,
    onAnchor: (LocalDate) -> Unit,
    onDay: (LocalDate) -> Unit,
    onOpen: (String) -> Unit,
    onAddAt: (LocalDate, LocalTime) -> Unit,
    /**
     * The room that scrolling content keeps free at its end for the add button. Zero without the
     * button.
     */
    addSpace: Dp,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        CalendarHeader(
            titles = view.titles(anchor, today),
            view = view,
            showToday = view.isAway(anchor, today),
            today = today,
            onTitle = { picking = true },
            onPrevious = { onAnchor(view.step(anchor, -1)) },
            onNext = { onAnchor(view.step(anchor, 1)) },
            onToday = { onAnchor(today) },
            onView = onView,
        )
        when (view) {
            CalendarView.MONTH -> {
                val large = LocalDensity.current.fontScale > LARGE_TEXT
                MonthPager(data, today, anchor, selected, onAnchor, onDay, large, addSpace)
            }

            CalendarView.WEEK, CalendarView.DAY -> {
                val openDay = { day: LocalDate ->
                    onAnchor(day)
                    onView(CalendarView.DAY)
                }
                TimePager(
                    data = data,
                    today = today,
                    anchor = anchor,
                    days = if (view == CalendarView.WEEK) DAYS_IN_WEEK else 1,
                    onAnchor = onAnchor,
                    actions = GridActions(onOpen, onAddAt, openDay),
                    addSpace = addSpace,
                )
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

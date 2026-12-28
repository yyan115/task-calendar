package app.taskcalendar.ui.calendar

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.taskcalendar.R
import app.taskcalendar.data.CalendarData
import app.taskcalendar.data.CalendarView
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.hourLabel
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** The height of an hour. It grows with the text size so two lines of text fit in half an hour. */
private val HourHeight = 56.dp
private const val LINES_PER_HOUR = 3

private const val WEEK_TEXT_SCALE = 1.0f
private const val FIRST_HOUR_SHOWN = 7
private const val CLOCK_REFRESH_MS = 30_000L

internal const val HOURS_PER_DAY = 24
internal const val MINUTES_PER_HOUR = 60

/** What the user can do in the time grid. */
internal class GridActions(
    val open: (String) -> Unit,
    val addAt: (LocalDate, LocalTime) -> Unit,
    val openDay: (LocalDate) -> Unit,
)

/** What the pages of the time grid share. */
internal data class TimeGrid(
    val data: CalendarData,
    val today: LocalDate,
    val now: LocalTime,
    val scroll: ScrollState,
    val hourHeight: Dp,
    val axisWidth: Dp,
    /** The room kept free below the last hour for the add button. */
    val addSpace: Dp,
    val actions: GridActions,
)

/** The weeks or the days, one page each, with the hours of the day down the side. */
@Composable
internal fun TimePager(
    state: CalendarState,
    actions: CalendarActions,
    addSpace: Dp,
) {
    val (data, today, anchor) = state
    val onAnchor = actions.onAnchor
    val week = state.view == CalendarView.WEEK
    val days = if (week) DAYS_IN_WEEK else 1
    val openDay = { day: LocalDate ->
        onAnchor(day)
        actions.onView(CalendarView.DAY)
    }
    // The pages mean other dates when the first day of the week changes, so the pager starts again.
    key(week, Display.firstDay) {
        val pager =
            rememberPagerState(initialPage = timePageOf(week, anchor)) {
                if (week) weekPageCount else dayPageCount
            }
        FollowAnchor(pager, week, anchor, onAnchor)
        CompositionLocalProvider(LocalDensity provides gridDensity(week)) {
            val line = lineHeightOf(MaterialTheme.typography.labelSmall)
            val hourHeight = max(HourHeight, line * LINES_PER_HOUR)
            val now = rememberNow()
            val grid =
                TimeGrid(
                    data = data,
                    today = today,
                    now = now,
                    scroll = rememberHourScroll(hourHeight, now.takeIf { anchor == today }),
                    hourHeight = hourHeight,
                    axisWidth = axisWidth(),
                    addSpace = addSpace,
                    actions = GridActions(actions.onOpen, actions.onAddAt, openDay),
                )
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                TimePage(grid, first = dateOfTimePage(week, page), days = days)
            }
        }
    }
}

private fun timePageOf(
    week: Boolean,
    date: LocalDate,
): Int = if (week) weekPageOf(date) else dayPageOf(date)

private fun dateOfTimePage(
    week: Boolean,
    page: Int,
): LocalDate = if (week) weekOfPage(page) else dayOfPage(page)

/** The anchor after a swipe to [page], or null when the anchor is on that page already. */
private fun movedAnchor(
    week: Boolean,
    current: LocalDate,
    page: Int,
): LocalDate? {
    if (timePageOf(week, current) == page) return null
    val start = dateOfTimePage(week, page)
    if (!week) return start
    // The same day of the week stays chosen.
    return start.plusDays(ChronoUnit.DAYS.between(startOfWeek(current), current))
}

/** Keeps the pager and the anchor together: each moves the other. */
@Composable
private fun FollowAnchor(
    pager: PagerState,
    week: Boolean,
    anchor: LocalDate,
    onAnchor: (LocalDate) -> Unit,
) {
    val currentAnchor by rememberUpdatedState(anchor)
    val report by rememberUpdatedState(onAnchor)
    // The anchor moves the pager, for the arrows, Today and the picker.
    LaunchedEffect(anchor) {
        val target = timePageOf(week, anchor)
        if (pager.currentPage != target) pager.scrollToPage(target)
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            movedAnchor(week, currentAnchor, page)?.let(report)
        }
    }
}

/**
 * Seven columns cannot hold large text, so the week keeps to the normal size. The day view is one
 * column wide and follows the text size of the phone.
 */
@Composable
private fun gridDensity(week: Boolean): Density {
    val outer = LocalDensity.current
    val capped = week && outer.fontScale > WEEK_TEXT_SCALE
    return if (capped) Density(outer.density, WEEK_TEXT_SCALE) else outer
}

/** Starts an hour before now on the day that is shown, or in the morning. */
@Composable
private fun rememberHourScroll(
    hourHeight: Dp,
    now: LocalTime?,
): ScrollState {
    val hour = now?.let { maxOf(it.hour - 1, 0) } ?: FIRST_HOUR_SHOWN
    // The label of an hour is centred on its line, so the first one starts a little above.
    val start = with(LocalDensity.current) { maxOf((hourHeight * hour - 12.dp).roundToPx(), 0) }
    return rememberScrollState(start)
}

/** The time of day, drawn again every half minute. */
@Composable
private fun rememberNow(): LocalTime {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(CLOCK_REFRESH_MS)
            now = LocalTime.now()
        }
    }
    return now
}

/** The width that the longest hour label needs, and the words "All day". */
@Composable
private fun axisWidth(): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall
    val allDay = stringResource(R.string.all_day)
    val density = LocalDensity.current
    val widest =
        remember(Display.use24Hours, Display.locale, style, allDay) {
            (0 until HOURS_PER_DAY)
                .map(::hourLabel)
                .plus(allDay)
                .maxOf { measurer.measure(it, style).size.width }
        }
    return with(density) { widest.toDp() } + 12.dp
}

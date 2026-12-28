package app.taskcalendar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.ItemState
import app.taskcalendar.core.calendarItems
import app.taskcalendar.data.CalendarData
import app.taskcalendar.data.CalendarView
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.calendarTitles
import app.taskcalendar.ui.longDate
import app.taskcalendar.ui.theme.LocalItemTones
import app.taskcalendar.ui.theme.Tone
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

private val firstMonth = YearMonth.of(1900, 1)
private val monthCount = ChronoUnit.MONTHS.between(firstMonth, YearMonth.of(2200, 12)).toInt() + 1

private fun pageOf(month: YearMonth) =
    ChronoUnit.MONTHS
        .between(firstMonth, month)
        .toInt()
        .coerceIn(0, monthCount - 1)

private fun monthOf(page: Int): YearMonth = firstMonth.plusMonths(page.toLong())

/** Above this font scale, the month and weekday names are abbreviated so that they fit. */
internal const val LARGE_TEXT = 1.25f

private fun weekdays(large: Boolean): List<String> {
    val first = Display.firstDay
    return (0L until 7L).map {
        first
            .plus(it)
            .getDisplayName(if (large) TextStyle.NARROW else TextStyle.SHORT, Display.locale)
    }
}

/** The six weeks that are shown for a month, starting on the first day of the week. */
fun gridDays(
    month: YearMonth,
    firstDay: DayOfWeek = Display.firstDay,
): List<LocalDate> {
    val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstDay))
    return (0L until 42).map { first.plusDays(it) }
}

/**
 * The calendar in one of its views. [anchor] is a day inside what is shown, and moving to another
 * month, week or day changes it. [selected] is the day whose list is open.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    /** The room that scrolling content keeps free at its end for the add button. Zero without the button. */
    addSpace: Dp,
    modifier: Modifier = Modifier,
) {
    val large = LocalDensity.current.fontScale > LARGE_TEXT
    var picking by rememberSaveable { mutableStateOf(false) }

    // Each view moves by its own step, and keeps the day of the month when it can.
    fun step(by: Int) =
        when (view) {
            CalendarView.MONTH -> {
                val month = YearMonth.from(anchor).plusMonths(by.toLong())
                month.atDay(minOf(anchor.dayOfMonth, month.lengthOfMonth()))
            }

            CalendarView.WEEK -> {
                anchor.plusWeeks(by.toLong())
            }

            CalendarView.DAY -> {
                anchor.plusDays(by.toLong())
            }
        }
    val away =
        when (view) {
            CalendarView.MONTH -> YearMonth.from(anchor) != YearMonth.from(today)
            CalendarView.WEEK -> startOfWeek(anchor) != startOfWeek(today)
            CalendarView.DAY -> anchor != today
        }
    val titles =
        when (view) {
            CalendarView.MONTH -> {
                YearMonth.from(anchor).let {
                    calendarTitles(it.atDay(1), it.atEndOfMonth(), today)
                }
            }

            CalendarView.WEEK -> {
                startOfWeek(anchor).let { calendarTitles(it, it.plusDays(6), today) }
            }

            CalendarView.DAY -> {
                calendarTitles(anchor, anchor, today)
            }
        }

    Column(modifier.fillMaxSize()) {
        CalendarHeader(
            titles = titles,
            view = view,
            showToday = away,
            today = today,
            onTitle = { picking = true },
            onPrevious = { onAnchor(step(-1)) },
            onNext = { onAnchor(step(1)) },
            onToday = { onAnchor(today) },
            onView = onView,
        )
        when (view) {
            CalendarView.MONTH -> {
                MonthPager(data, today, anchor, selected, onAnchor, onDay, large, addSpace)
            }

            CalendarView.WEEK, CalendarView.DAY -> {
                TimePager(
                    data = data,
                    today = today,
                    anchor = anchor,
                    days = if (view == CalendarView.WEEK) DAYS_IN_WEEK else 1,
                    onAnchor = onAnchor,
                    onOpen = onOpen,
                    onAddAt = onAddAt,
                    onDay = {
                        onAnchor(it)
                        onView(CalendarView.DAY)
                    },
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
                onAnchor(month.atDay(minOf(anchor.dayOfMonth, month.lengthOfMonth())))
            },
            onDate = {
                picking = false
                onAnchor(it)
            },
            onDismiss = { picking = false },
        )
    }
}

/** The months, one page each. Swiping to another month moves the anchor. */
@Composable
private fun MonthPager(
    data: CalendarData,
    today: LocalDate,
    anchor: LocalDate,
    selected: LocalDate,
    onAnchor: (LocalDate) -> Unit,
    onDay: (LocalDate) -> Unit,
    large: Boolean,
    addSpace: Dp,
) {
    val pager = rememberPagerState(initialPage = pageOf(YearMonth.from(anchor))) { monthCount }
    val currentAnchor by rememberUpdatedState(anchor)
    val report by rememberUpdatedState(onAnchor)
    // The anchor moves the pager, for the arrows, Today and the picker.
    LaunchedEffect(anchor) {
        val target = pageOf(YearMonth.from(anchor))
        if (pager.currentPage != target) pager.scrollToPage(target)
    }
    // A swipe moves the anchor.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            val month = monthOf(page)
            if (YearMonth.from(currentAnchor) != month) {
                report(month.atDay(minOf(currentAnchor.dayOfMonth, month.lengthOfMonth())))
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        weekdays(large).forEach {
            Text(
                it,
                Modifier.weight(1f).clearAndSetSemantics { },
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
        }
    }
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
        MonthGrid(monthOf(page), data, today, selected, onDay, addSpace)
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    data: CalendarData,
    today: LocalDate,
    selected: LocalDate,
    onDay: (LocalDate) -> Unit,
    addSpace: Dp,
) {
    val days = remember(month, Display.firstDay) { gridDays(month) }
    val items =
        remember(data, month, today) {
            calendarItems(data.entries, data.records, days.first(), days.last(), today).groupBy {
                it.date
            }
        }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val chipStyle = cellTextStyle()
        // Sizes follow the font size, so large text gets fewer names instead of clipped ones.
        val chipLine = lineHeightOf(chipStyle) + 2.dp
        val numberSize = max(24.dp, lineHeightOf(MaterialTheme.typography.bodyMedium) + 4.dp)
        // The smallest row holds the day number and one name, with 1dp to spare when sizes round to pixels.
        val rowHeight = max(maxHeight / 6, max(48.dp, numberSize + chipLine + 9.dp))
        val capacity =
            ((rowHeight - numberSize - 6.dp) / (chipLine + 2.dp)).toInt().coerceAtLeast(0)
        // A cell too narrow for a few letters shows dots.
        val letters =
            with(density) { (maxWidth / 7 - 8.dp).toPx() / (chipStyle.fontSize.toPx() * 0.55f) }
        val dots = letters < 4f || capacity == 0
        // The room beside the day number, and the width of one character of a count there.
        val beside = (maxWidth / 7 - numberSize) / 2
        val character = with(density) { (chipStyle.fontSize.toPx() * 0.62f).toDp() }

        // Weeks that scroll can move clear of the add button.
        val scrolls = rowHeight * 6 > maxHeight + 1.dp
        Column(
            if (scrolls) {
                Modifier.verticalScroll(rememberScrollState()).padding(bottom = addSpace)
            } else {
                Modifier
            },
        ) {
            days.chunked(7).forEach { week ->
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Row(Modifier.fillMaxWidth().height(rowHeight - 0.5.dp)) {
                    week.forEach { day ->
                        DayCell(
                            day = day,
                            items = items[day].orEmpty(),
                            inMonth = YearMonth.from(day) == month,
                            today = today,
                            selected = day == selected,
                            numberSize = numberSize,
                            capacity = capacity,
                            dots = dots,
                            beside = beside,
                            character = character,
                            onTap = { onDay(day) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    items: List<AgendaItem>,
    inMonth: Boolean,
    today: LocalDate,
    selected: Boolean,
    numberSize: Dp,
    capacity: Int,
    dots: Boolean,
    beside: Dp,
    character: Dp,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val resources = LocalResources.current
    val isToday = day == today
    val todayTone = LocalItemTones.current.today
    val description =
        buildString {
            append(longDate(day, today))
            if (items.isNotEmpty()) {
                append(", ")
                append(resources.getQuantityString(R.plurals.day_items, items.size, items.size))
                append(": ")
                append(items.joinToString { it.title })
            }
        }
    Column(
        modifier
            .background(if (selected) colors.surfaceContainerHigh else Color.Transparent)
            .clickable(role = Role.Button, onClick = onTap)
            // The description is read in place of the short names drawn in the cell.
            .semantics {
                contentDescription = description
                this.selected = selected
                testTag = "day-$day"
            }.padding(horizontal = 1.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // With room for one line only, as in landscape, the first name stays and the count of the
        // rest moves beside the day number.
        val countBeside =
            !dots && capacity == 1 && items.size > 1 &&
                beside >= character * "+${items.size - 1}".length
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(numberSize)
                    .background(
                        if (isToday) todayTone.container else Color.Transparent,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color =
                        when {
                            isToday -> todayTone.content
                            inMonth -> colors.onSurface
                            else -> colors.onSurfaceVariant
                        },
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (countBeside) More(items.size - 1, Modifier.align(Alignment.CenterEnd))
        }
        if (dots) {
            Dots(items)
        } else {
            val visible =
                when {
                    items.size <= capacity -> items.size
                    countBeside -> 1
                    else -> capacity - 1
                }
            items.take(visible).forEach { Chip(it) }
            if (!countBeside && items.size > visible) More(items.size - visible)
        }
    }
}

@Composable
internal fun toneOf(item: AgendaItem): Tone {
    val tones = LocalItemTones.current
    return when (item.state) {
        ItemState.EVENT -> tones.event
        ItemState.DUE -> tones.task
        ItemState.OVERDUE -> tones.overdue
        ItemState.DONE -> tones.done
        ItemState.SKIPPED -> tones.skipped
        ItemState.PLANNED -> tones.planned
    }
}

@Composable
private fun Chip(item: AgendaItem) {
    val tone = toneOf(item)
    Text(
        item.title,
        style = cellTextStyle(),
        color = tone.content,
        textDecoration = if (item.state == ItemState.DONE) TextDecoration.LineThrough else null,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(tone.container, RoundedCornerShape(4.dp))
                .padding(horizontal = 3.dp, vertical = 1.dp)
                .testTag("chip"),
    )
}

/** How many more items the day has than it names. */
@Composable
private fun More(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        stringResource(R.string.more_items, count),
        modifier = modifier,
        style = cellTextStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun Dots(items: List<AgendaItem>) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items.take(3).forEach {
            Box(Modifier.size(6.dp).background(toneOf(it).content, CircleShape))
        }
    }
}

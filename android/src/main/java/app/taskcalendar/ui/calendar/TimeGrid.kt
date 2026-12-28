package app.taskcalendar.ui.calendar

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.DAY_MINUTES
import app.taskcalendar.core.ItemState
import app.taskcalendar.core.calendarItems
import app.taskcalendar.core.layoutSpans
import app.taskcalendar.core.spanOf
import app.taskcalendar.data.CalendarData
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.hourLabel
import app.taskcalendar.ui.longDate
import app.taskcalendar.ui.theme.LocalItemTones
import app.taskcalendar.ui.timeRange
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/** The height of an hour. It grows with the text size so two lines of text fit in half an hour. */
val HourHeight = 56.dp

/** A tap on an empty place starts an item at the half hour before it. */
private const val SNAP_MINUTES = 30
private val NARROW_BLOCK = 64.dp
private const val WEEK_TEXT_SCALE = 1.0f
private const val FIRST_HOUR_SHOWN = 7
private const val CLOCK_REFRESH_MS = 30_000L
private const val ALL_DAY_ROWS_WEEK = 3
private const val ALL_DAY_ROWS_DAY = 8

/** The weeks or the days, one page each, with the hours of the day down the side. */
@Composable
internal fun TimePager(
    data: CalendarData,
    today: LocalDate,
    anchor: LocalDate,
    days: Int,
    onAnchor: (LocalDate) -> Unit,
    onOpen: (String) -> Unit,
    onAddAt: (LocalDate, LocalTime) -> Unit,
    onDay: (LocalDate) -> Unit,
    addSpace: Dp,
) {
    val week = days == DAYS_IN_WEEK
    // The pages mean other dates when the first day of the week changes, so the pager starts again.
    key(week, Display.firstDay) {
        val pager =
            rememberPagerState(initialPage = if (week) weekPageOf(anchor) else dayPageOf(anchor)) {
                if (week) weekPageCount else dayPageCount
            }
        val currentAnchor by rememberUpdatedState(anchor)
        val report by rememberUpdatedState(onAnchor)
        // The anchor moves the pager, for the arrows, Today and the picker.
        LaunchedEffect(anchor) {
            val target = if (week) weekPageOf(anchor) else dayPageOf(anchor)
            if (pager.currentPage != target) pager.scrollToPage(target)
        }
        // A swipe moves the anchor, and keeps the day of the week.
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.collect { page ->
                val current = currentAnchor
                if (week && weekPageOf(current) != page) {
                    report(
                        weekOfPage(page)
                            .plusDays(ChronoUnit.DAYS.between(startOfWeek(current), current)),
                    )
                } else if (!week && dayPageOf(current) != page) {
                    report(dayOfPage(page))
                }
            }
        }

        // Seven columns cannot hold large text, so the week keeps to the normal size. The day view
        // is one column wide and follows the text size of the phone.
        val outer = LocalDensity.current
        val density =
            if (week &&
                outer.fontScale > WEEK_TEXT_SCALE
            ) {
                Density(outer.density, WEEK_TEXT_SCALE)
            } else {
                outer
            }
        CompositionLocalProvider(LocalDensity provides density) {
            val hourHeight = max(HourHeight, lineHeightOf(MaterialTheme.typography.labelSmall) * 3)
            val axis = axisWidth()
            val now = rememberNow()
            // The label of an hour is centred on its line, so the first one starts a little above.
            val scroll =
                rememberScrollState(
                    with(density) {
                        val hour = if (anchor == today) maxOf(now.hour - 1, 0) else FIRST_HOUR_SHOWN
                        maxOf((hourHeight * hour - 12.dp).roundToPx(), 0)
                    },
                )
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                TimePage(
                    first = if (week) weekOfPage(page) else dayOfPage(page),
                    days = days,
                    data = data,
                    today = today,
                    now = now,
                    scroll = scroll,
                    hourHeight = hourHeight,
                    axis = axis,
                    onOpen = onOpen,
                    onAddAt = onAddAt,
                    onDay = onDay,
                    addSpace = addSpace,
                )
            }
        }
    }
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
    val measurer: TextMeasurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall
    val allDay = stringResource(R.string.all_day)
    val density = LocalDensity.current
    val widest =
        remember(Display.use24Hours, Display.locale, style, allDay) {
            (0..23).map(::hourLabel).plus(allDay).maxOf { measurer.measure(it, style).size.width }
        }
    return with(density) { widest.toDp() } + 12.dp
}

@Composable
private fun TimePage(
    first: LocalDate,
    days: Int,
    data: CalendarData,
    today: LocalDate,
    now: LocalTime,
    scroll: ScrollState,
    hourHeight: Dp,
    axis: Dp,
    onOpen: (String) -> Unit,
    onAddAt: (LocalDate, LocalTime) -> Unit,
    onDay: (LocalDate) -> Unit,
    addSpace: Dp,
) {
    val dates = remember(first, days) { List(days) { first.plusDays(it.toLong()) } }
    val items =
        remember(data, first, days, today) {
            calendarItems(data.entries, data.records, first, first.plusDays(days - 1L), today)
                .groupBy {
                    it.date
                }
        }
    val week = days == DAYS_IN_WEEK
    Column(Modifier.fillMaxSize().testTag(if (week) "week-view" else "day-view")) {
        Row(Modifier.fillMaxWidth().padding(start = axis)) {
            dates.forEach { DayHeader(it, today, week, onDay, Modifier.weight(1f)) }
        }
        val allDay = dates.map { date -> items[date].orEmpty().filter { it.startTime == null } }
        if (allDay.any { it.isNotEmpty() }) {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Box(
                    Modifier.width(axis).padding(end = 6.dp, top = 2.dp),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    Text(
                        stringResource(R.string.all_day),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                dates.forEachIndexed { index, date ->
                    AllDayColumn(
                        date = date,
                        items = allDay[index],
                        limit = if (week) ALL_DAY_ROWS_WEEK else ALL_DAY_ROWS_DAY,
                        onOpen = onOpen,
                        onDay = onDay,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("time-scroll")
                .verticalScroll(scroll)
                .padding(bottom = addSpace),
        ) {
            HourAxis(axis, hourHeight)
            dates.forEach { date ->
                DayColumn(
                    date = date,
                    items = items[date].orEmpty().filter { it.startTime != null },
                    today = today,
                    now = now,
                    wide = !week,
                    hourHeight = hourHeight,
                    onOpen = onOpen,
                    onAddAt = onAddAt,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** The weekday and the number of a date. In the week view a tap opens the day. */
@Composable
private fun DayHeader(
    date: LocalDate,
    today: LocalDate,
    week: Boolean,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tone = LocalItemTones.current.today
    val isToday = date == today
    val large = LocalDensity.current.fontScale > LARGE_TEXT
    val open = stringResource(R.string.open_day)
    val description = longDate(date, today)
    // The circle grows with the number inside it.
    val circle = max(32.dp, lineHeightOf(MaterialTheme.typography.titleSmall) + 8.dp)
    val name =
        date.dayOfWeek
            .getDisplayName(if (large) TextStyle.NARROW else TextStyle.SHORT, Display.locale)
    Column(
        modifier
            .then(
                if (week) {
                    Modifier.pointerInput(date) { detectTapGestures { onDay(date) } }
                } else {
                    Modifier
                },
            ).clearAndSetSemantics {
                contentDescription = description
                testTag = "header-$date"
                if (week) {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(open) {
                                onDay(date)
                                true
                            },
                        )
                }
            }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            Modifier
                .size(circle)
                .background(if (isToday) tone.container else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                color = if (isToday) tone.content else colors.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Items without a time, in the order of the day, as many as fit and a count of the rest. */
@Composable
private fun AllDayColumn(
    date: LocalDate,
    items: List<AgendaItem>,
    limit: Int,
    onOpen: (String) -> Unit,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    val style = cellTextStyle()
    val height = lineHeightOf(style) + 4.dp
    val gap = 2.dp
    val shown = if (items.size <= limit) items else items.take(limit - 1)
    val open by rememberUpdatedState(onOpen)
    val openDay by rememberUpdatedState(onDay)
    Column(
        modifier
            .pointerInput(items, shown, height) {
                detectTapGestures { tap ->
                    val row = (tap.y / (height + gap).toPx()).toInt()
                    when {
                        row < shown.size -> open(shown[row].entryId)
                        items.size > shown.size -> openDay(date)
                    }
                }
            }.testTag("all-day-$date")
            .padding(horizontal = 1.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        shown.forEach { item ->
            val tone = toneOf(item)
            Text(
                item.title,
                style = style,
                color = tone.content,
                textDecoration =
                    if (item.state ==
                        ItemState.DONE
                    ) {
                        TextDecoration.LineThrough
                    } else {
                        null
                    },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(height)
                        .background(tone.container, RoundedCornerShape(4.dp))
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                        .testTag("chip"),
            )
        }
        if (items.size > shown.size) {
            Text(
                stringResource(R.string.more_items, items.size - shown.size),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.height(height).padding(horizontal = 3.dp),
            )
        }
    }
}

@Composable
private fun HourAxis(
    width: Dp,
    hourHeight: Dp,
) {
    val line = lineHeightOf(MaterialTheme.typography.labelSmall)
    Box(Modifier.width(width).height(hourHeight * 24)) {
        for (hour in 1..23) {
            Text(
                hourLabel(hour),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.End,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = hourHeight * hour - line / 2)
                        .padding(end = 6.dp),
            )
        }
    }
}

/**
 * One day of hours. Items with a time are blocks, side by side where they overlap. A tap on a block
 * opens it, and a tap on an empty place starts a new item at that time. The blocks have no buttons
 * of their own, because blocks of half an hour are smaller than a finger.
 */
@Composable
private fun DayColumn(
    date: LocalDate,
    items: List<AgendaItem>,
    today: LocalDate,
    now: LocalTime,
    wide: Boolean,
    hourHeight: Dp,
    onOpen: (String) -> Unit,
    onAddAt: (LocalDate, LocalTime) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val spans =
        remember(items) {
            items.map { spanOf(it.entryId, requireNotNull(it.startTime), it.endTime) }
        }
    val slots = remember(spans) { layoutSpans(spans).associateBy { it.id } }
    val open by rememberUpdatedState(onOpen)
    val add by rememberUpdatedState(onAddAt)
    BoxWithConstraints(
        modifier
            .height(hourHeight * 24)
            .drawBehind {
                val hour = hourHeight.toPx()
                val thin = 0.5.dp.toPx()
                for (index in 0..23) {
                    drawLine(
                        colors.outlineVariant,
                        Offset(0f, index * hour),
                        Offset(size.width, index * hour),
                        thin,
                    )
                }
                drawLine(colors.outlineVariant, Offset(0f, 0f), Offset(0f, size.height), thin)
            }.pointerInput(items, hourHeight) {
                detectTapGestures { tap ->
                    val minute = hourHeight.toPx() / 60f
                    val width = size.width.toFloat()
                    val hit =
                        items.indices.lastOrNull { index ->
                            val span = spans[index]
                            val slot = slots.getValue(span.id)
                            tap.y >= span.start * minute && tap.y < span.end * minute &&
                                tap.x >= width * slot.column / slot.columns &&
                                tap.x < width * (slot.column + 1) / slot.columns
                        }
                    if (hit != null) {
                        open(items[hit].entryId)
                    } else {
                        val start =
                            (tap.y / minute).toInt().coerceIn(0, DAY_MINUTES - 1) / SNAP_MINUTES *
                                SNAP_MINUTES
                        add(date, LocalTime.of(start / 60, start % 60))
                    }
                }
            }.testTag("slot-$date"),
    ) {
        val minute = hourHeight / 60
        items.forEachIndexed { index, item ->
            val span = spans[index]
            val slot = slots.getValue(span.id)
            val width = maxWidth / slot.columns
            Block(
                item = item,
                wide = wide,
                modifier =
                    Modifier
                        .offset(x = width * slot.column, y = minute * span.start)
                        .size(width, minute * (span.end - span.start)),
                onOpen = { open(item.entryId) },
            )
        }
        if (date == today) {
            val tone = LocalItemTones.current.today
            val y = minute * (now.hour * 60 + now.minute)
            Box(
                Modifier
                    .offset(y = y - 1.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(tone.container)
                    .testTag("now-line"),
            )
            Box(
                Modifier
                    .offset(x = (-4).dp, y = y - 4.dp)
                    .size(8.dp)
                    .background(tone.container, CircleShape),
            )
        }
    }
}

/** The title of an item, in its colour, with the time under it when there is room. */
@Composable
private fun Block(
    item: AgendaItem,
    wide: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    val tone = toneOf(item)
    val openLabel = stringResource(R.string.open_item)
    val times = timeRange(item.startTime, item.endTime)
    val description = "${item.title}, $times"
    val style = cellTextStyle()
    BoxWithConstraints(
        modifier
            .padding(1.dp)
            .background(tone.container, RoundedCornerShape(4.dp))
            .clearAndSetSemantics {
                contentDescription = description
                testTag = "block"
                customActions =
                    listOf(
                        CustomAccessibilityAction(openLabel) {
                            onOpen()
                            true
                        },
                    )
            }.padding(horizontal = 3.dp, vertical = 2.dp),
    ) {
        val line = lineHeightOf(style)
        val lines = (maxHeight / line).toInt().coerceAtLeast(1)
        // A block too narrow for words has one word on each line, cut at the edge, so that no
        // word is broken apart.
        val narrow = maxWidth < NARROW_BLOCK
        Column {
            Text(
                if (narrow) item.title.replace(' ', '\n') else item.title,
                style = style,
                fontWeight = FontWeight.Medium,
                color = tone.content,
                textDecoration =
                    if (item.state ==
                        ItemState.DONE
                    ) {
                        TextDecoration.LineThrough
                    } else {
                        null
                    },
                maxLines = if (wide && lines > 1) lines - 1 else lines,
                softWrap = !narrow,
                overflow = if (narrow) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = Modifier.testTag("chip"),
            )
            if (wide && lines > 1) {
                Text(
                    times,
                    style = style,
                    color = tone.content,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("chip"),
                )
            }
        }
    }
}

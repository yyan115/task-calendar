package app.taskcalendar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import app.taskcalendar.ui.longDate
import app.taskcalendar.ui.monthTitle
import app.taskcalendar.ui.shortMonthTitle
import app.taskcalendar.ui.theme.LocalItemTones
import app.taskcalendar.ui.theme.Tone
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.launch

private val firstMonth = YearMonth.of(1900, 1)
private val monthCount = ChronoUnit.MONTHS.between(firstMonth, YearMonth.of(2200, 12)).toInt() + 1

private fun pageOf(month: YearMonth) = ChronoUnit.MONTHS.between(firstMonth, month).toInt().coerceIn(0, monthCount - 1)

private fun monthOf(page: Int): YearMonth = firstMonth.plusMonths(page.toLong())

/** Above this font scale, the month and weekday names are abbreviated so that they fit. */
private const val LARGE_TEXT = 1.25f

private fun weekdays(large: Boolean) =
    DayOfWeek.entries.map { it.getDisplayName(if (large) TextStyle.NARROW else TextStyle.SHORT, Locale.UK) }

/** The six weeks, Monday first, that are shown for a month. */
fun gridDays(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L until 42).map { first.plusDays(it) }
}

/** A month that fills the screen, with the names of tasks and events in each day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    data: CalendarData,
    today: LocalDate,
    selected: LocalDate,
    onDay: (LocalDate) -> Unit,
    /** Null when another add button is on screen. */
    onAdd: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val large = LocalDensity.current.fontScale > LARGE_TEXT
    val pager = rememberPagerState(initialPage = pageOf(YearMonth.from(selected))) { monthCount }
    val scope = rememberCoroutineScope()
    val shown = monthOf(pager.currentPage)

    Column(modifier.fillMaxSize()) {
        // With large text on a narrow screen the buttons move below the month.
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (large) shortMonthTitle(shown) else monthTitle(shown),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(end = 8.dp).testTag("month-title"),
            )
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) {
                    Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_month))
                }
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                    Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_month))
                }
                IconButton(onClick = { scope.launch { pager.scrollToPage(pageOf(YearMonth.from(today))) } }) {
                    Icon(painterResource(R.drawable.ic_today), stringResource(R.string.today))
                }
                if (onAdd != null) {
                    FilledTonalIconButton(onClick = onAdd) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add))
                    }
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
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            MonthGrid(monthOf(page), data, today, selected, onDay)
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    data: CalendarData,
    today: LocalDate,
    selected: LocalDate,
    onDay: (LocalDate) -> Unit,
) {
    val days = remember(month) { gridDays(month) }
    val items = remember(data, month, today) {
        calendarItems(data.entries, data.records, days.first(), days.last(), today).groupBy { it.date }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val chipStyle = MaterialTheme.typography.labelSmall
        // Sizes follow the font size, so large text gets fewer names instead of clipped ones.
        val chipLine = with(density) { chipStyle.lineHeight.toDp() } + 2.dp
        val numberSize = max(24.dp, with(density) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() } + 4.dp)
        val rowHeight = max(maxHeight / 6, max(48.dp, numberSize + chipLine + 8.dp))
        val capacity = ((rowHeight - numberSize - 6.dp) / (chipLine + 2.dp)).toInt().coerceAtLeast(0)
        // A cell too narrow for a few letters shows dots.
        val letters = with(density) { (maxWidth / 7 - 8.dp).toPx() / (chipStyle.fontSize.toPx() * 0.55f) }
        val dots = letters < 4f || capacity == 0
        // The room beside the day number, and the width of one character of a count there.
        val beside = (maxWidth / 7 - numberSize) / 2
        val character = with(density) { (chipStyle.fontSize.toPx() * 0.62f).toDp() }

        Column(if (rowHeight * 6 > maxHeight + 1.dp) Modifier.verticalScroll(rememberScrollState()) else Modifier) {
            days.chunked(7).forEach { week ->
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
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
    val description = buildString {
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
            }
            .padding(horizontal = 1.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // With room for one line only, as in landscape, the first name stays and the count of the
        // rest moves beside the day number.
        val countBeside = !dots && capacity == 1 && items.size > 1 &&
            beside >= character * "+${items.size - 1}".length
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(numberSize).background(if (isToday) colors.primary else Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        isToday -> colors.onPrimary
                        inMonth -> colors.onSurface
                        else -> colors.outline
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
            val visible = when {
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
private fun toneOf(item: AgendaItem): Tone {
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
        style = MaterialTheme.typography.labelSmall,
        color = tone.content,
        textDecoration = if (item.state == ItemState.DONE) TextDecoration.LineThrough else null,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth()
            .background(tone.container, RoundedCornerShape(4.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp)
            .testTag("chip"),
    )
}

/** How many more items the day has than it names. */
@Composable
private fun More(count: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.more_items, count),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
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

package app.taskcalendar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.DAY_MINUTES
import app.taskcalendar.core.Slot
import app.taskcalendar.core.Span
import app.taskcalendar.core.layoutSpans
import app.taskcalendar.core.spanOf
import app.taskcalendar.ui.hourLabel
import app.taskcalendar.ui.theme.LocalItemTones
import java.time.LocalDate
import java.time.LocalTime

/** A tap on an empty place starts an item at the half hour before it. */
private const val SNAP_MINUTES = 30

/** An item with the minutes it covers and its place among the items that overlap it. */
private data class Placed(
    val item: AgendaItem,
    val span: Span,
    val slot: Slot,
) {
    /** Whether a tap is on this block. [minute] is the height of a minute. */
    fun covers(
        tap: Offset,
        minute: Float,
        width: Float,
    ): Boolean {
        val inTime = tap.y >= span.start * minute && tap.y < span.end * minute
        val left = width * slot.column / slot.columns
        val right = width * (slot.column + 1) / slot.columns
        return inTime && tap.x >= left && tap.x < right
    }
}

private fun place(items: List<AgendaItem>): List<Placed> {
    // The items without a time are above the hours.
    val timed =
        items.mapNotNull { item ->
            item.startTime?.let { item to spanOf(item.entryId, it, item.endTime) }
        }
    val slots = layoutSpans(timed.map { it.second }).associateBy { it.id }
    return timed.map { (item, span) -> Placed(item, span, slots.getValue(span.id)) }
}

/** The start of the half hour that holds a minute of the day. */
private fun snapped(minute: Int): LocalTime {
    val start = minute.coerceIn(0, DAY_MINUTES - 1) / SNAP_MINUTES * SNAP_MINUTES
    return LocalTime.of(start / MINUTES_PER_HOUR, start % MINUTES_PER_HOUR)
}

@Composable
internal fun HourAxis(
    width: Dp,
    hourHeight: Dp,
) {
    val line = lineHeightOf(MaterialTheme.typography.labelSmall)
    Box(Modifier.width(width).height(hourHeight * HOURS_PER_DAY)) {
        for (hour in 1 until HOURS_PER_DAY) {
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

/** A line above each hour and one down the left side. */
private fun Modifier.hourLines(
    color: Color,
    hourHeight: Dp,
) = drawBehind {
    val hour = hourHeight.toPx()
    val thin = 0.5.dp.toPx()
    for (index in 0 until HOURS_PER_DAY) {
        drawLine(color, Offset(0f, index * hour), Offset(size.width, index * hour), thin)
    }
    drawLine(color, Offset(0f, 0f), Offset(0f, size.height), thin)
}

/**
 * One day of hours. Items with a time are blocks, side by side where they overlap. A tap on a block
 * opens it, and a tap on an empty place starts a new item at that time. The blocks have no buttons
 * of their own, because blocks of half an hour are smaller than a finger.
 */
@Composable
internal fun DayColumn(
    grid: TimeGrid,
    date: LocalDate,
    items: List<AgendaItem>,
    wide: Boolean,
    modifier: Modifier,
) {
    val placed = remember(items) { place(items) }
    val actions by rememberUpdatedState(grid.actions)
    BoxWithConstraints(
        modifier
            .height(grid.hourHeight * HOURS_PER_DAY)
            .hourLines(MaterialTheme.colorScheme.outlineVariant, grid.hourHeight)
            .pointerInput(items, grid.hourHeight) {
                detectTapGestures { tap ->
                    val minute = grid.hourHeight.toPx() / MINUTES_PER_HOUR
                    val width = size.width.toFloat()
                    val hit = placed.lastOrNull { it.covers(tap, minute, width) }
                    if (hit != null) {
                        actions.open(hit.item.entryId)
                    } else {
                        actions.addAt(date, snapped((tap.y / minute).toInt()))
                    }
                }
            }.testTag("slot-$date"),
    ) {
        val minute = grid.hourHeight / MINUTES_PER_HOUR
        placed.forEach { (item, span, slot) ->
            val width = maxWidth / slot.columns
            Block(
                item = item,
                wide = wide,
                modifier =
                    Modifier
                        .offset(x = width * slot.column, y = minute * span.start)
                        .size(width, minute * (span.end - span.start)),
                onOpen = { actions.open(item.entryId) },
            )
        }
        if (date == grid.today) {
            NowLine(minute * (grid.now.hour * MINUTES_PER_HOUR + grid.now.minute))
        }
    }
}

/** Where the day has got to. */
@Composable
private fun NowLine(y: Dp) {
    val color = LocalItemTones.current.today.container
    Box(
        Modifier
            .offset(y = y - 1.dp)
            .fillMaxWidth()
            .height(2.dp)
            .background(color)
            .testTag("now-line"),
    )
    Box(
        Modifier
            .offset(x = (-4).dp, y = y - 4.dp)
            .size(8.dp)
            .background(color, CircleShape),
    )
}

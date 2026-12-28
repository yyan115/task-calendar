package app.taskcalendar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.ItemState
import app.taskcalendar.ui.longDate
import app.taskcalendar.ui.theme.LocalItemTones
import app.taskcalendar.ui.theme.Tone
import java.time.LocalDate

private const val MOST_DOTS = 3

/** What one cell of the month shows. */
internal data class DayContent(
    val date: LocalDate,
    val items: List<AgendaItem>,
    val inMonth: Boolean,
    val today: Boolean,
    val selected: Boolean,
)

/** The date and the names of the day's items, read out in place of the short names drawn. */
@Composable
private fun description(
    day: DayContent,
    today: LocalDate,
): String {
    val date = longDate(day.date, today)
    val items = day.items
    if (items.isEmpty()) return date
    val count =
        LocalResources.current.getQuantityString(R.plurals.day_items, items.size, items.size)
    return "$date, $count: ${items.joinToString { it.title }}"
}

@Composable
internal fun DayCell(
    day: DayContent,
    today: LocalDate,
    sizes: CellSizes,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val spoken = description(day, today)
    Column(
        modifier
            .background(if (day.selected) colors.surfaceContainerHigh else Color.Transparent)
            .clickable(role = Role.Button, onClick = onTap)
            .semantics {
                contentDescription = spoken
                selected = day.selected
                testTag = "day-${day.date}"
            }.padding(horizontal = 1.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val countBeside = sizes.countBeside(day.items.size)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            DayNumber(day, sizes.numberSize)
            if (countBeside) More(day.items.size - 1, Modifier.align(Alignment.CenterEnd))
        }
        if (sizes.dots) {
            Dots(day.items)
        } else {
            val visible = sizes.names(day.items.size)
            day.items.take(visible).forEach { Chip(it) }
            if (!countBeside && day.items.size > visible) More(day.items.size - visible)
        }
    }
}

@Composable
private fun DayNumber(
    day: DayContent,
    size: Dp,
) {
    val colors = MaterialTheme.colorScheme
    val tone = LocalItemTones.current.today
    Box(
        Modifier
            .size(size)
            .background(if (day.today) tone.container else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (day.today) FontWeight.Bold else FontWeight.Normal,
            color =
                when {
                    day.today -> tone.content
                    day.inMonth -> colors.onSurface
                    else -> colors.onSurfaceVariant
                },
            maxLines = 1,
            softWrap = false,
        )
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
        textDecoration = TextDecoration.LineThrough.takeIf { item.state == ItemState.DONE },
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
        items.take(MOST_DOTS).forEach {
            Box(Modifier.size(6.dp).background(toneOf(it).content, CircleShape))
        }
    }
}

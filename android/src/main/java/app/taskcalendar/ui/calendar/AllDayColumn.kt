package app.taskcalendar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.ItemState
import java.time.LocalDate

private val RowGap = 2.dp

/** Items without a time, in the order of the day, as many as fit and a count of the rest. */
@Composable
internal fun AllDayColumn(
    date: LocalDate,
    items: List<AgendaItem>,
    limit: Int,
    actions: GridActions,
    modifier: Modifier,
) {
    val height = lineHeightOf(cellTextStyle()) + 4.dp
    val shown = if (items.size <= limit) items else items.take(limit - 1)
    val current by rememberUpdatedState(actions)
    Column(
        modifier
            .pointerInput(items, shown, height) {
                detectTapGestures { tap ->
                    val row = (tap.y / (height + RowGap).toPx()).toInt()
                    // Under the named items is the count of the rest.
                    if (row < shown.size) {
                        current.open(shown[row].entryId)
                    } else {
                        current.openDay(date)
                    }
                }
            }.testTag("all-day-$date")
            .padding(horizontal = 1.dp),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        shown.forEach { AllDayChip(it, height) }
        if (items.size > shown.size) HiddenCount(items.size - shown.size, height)
    }
}

@Composable
private fun AllDayChip(
    item: AgendaItem,
    height: Dp,
) {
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
                .height(height)
                .background(tone.container, RoundedCornerShape(4.dp))
                .padding(horizontal = 3.dp, vertical = 1.dp)
                .testTag("chip"),
    )
}

@Composable
private fun HiddenCount(
    count: Int,
    height: Dp,
) {
    Text(
        stringResource(R.string.more_items, count),
        style = cellTextStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.height(height).padding(horizontal = 3.dp),
    )
}

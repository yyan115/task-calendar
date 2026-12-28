package app.taskcalendar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.ItemState
import app.taskcalendar.ui.timeRange

private val NarrowBlock = 64.dp

/** The title of an item, in its colour, with the time under it when there is room. */
@Composable
internal fun Block(
    item: AgendaItem,
    wide: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    val openLabel = stringResource(R.string.open_item)
    val times = timeRange(item.startTime, item.endTime)
    val description = "${item.title}, $times"
    val style = cellTextStyle()
    BoxWithConstraints(
        modifier
            .padding(1.dp)
            .background(toneOf(item).container, RoundedCornerShape(4.dp))
            .clearAndSetSemantics {
                contentDescription = description
                testTag = "block"
                opens(openLabel, onOpen)
            }.padding(horizontal = 3.dp, vertical = 2.dp),
    ) {
        val lines = (maxHeight / lineHeightOf(style)).toInt().coerceAtLeast(1)
        // A time takes a line of its own, when the block has two or more.
        val timed = wide && lines > 1
        val narrow = maxWidth < NarrowBlock
        Column {
            BlockTitle(item, lines = if (timed) lines - 1 else lines, narrow = narrow)
            if (timed) {
                Text(
                    times,
                    style = style,
                    color = toneOf(item).content,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("chip"),
                )
            }
        }
    }
}

@Composable
private fun BlockTitle(
    item: AgendaItem,
    lines: Int,
    narrow: Boolean,
) {
    // A block too narrow for words has one word on each line, cut at the edge, so that no
    // word is broken apart.
    Text(
        if (narrow) item.title.replace(' ', '\n') else item.title,
        style = cellTextStyle(),
        fontWeight = FontWeight.Medium,
        color = toneOf(item).content,
        textDecoration = TextDecoration.LineThrough.takeIf { item.state == ItemState.DONE },
        maxLines = lines,
        softWrap = !narrow,
        overflow = if (narrow) TextOverflow.Clip else TextOverflow.Ellipsis,
        modifier = Modifier.testTag("chip"),
    )
}

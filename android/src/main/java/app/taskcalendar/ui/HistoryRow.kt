package app.taskcalendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.Action
import app.taskcalendar.core.Record
import app.taskcalendar.ui.components.readingWidth
import java.time.LocalDate

private val LineInset = 12.dp
private val LineTop = 28.dp
private val LineWidth = 2.dp

/** The line to the next record, drawn behind so the row keeps the height of its text. */
private fun Modifier.lineToNext(color: Color) =
    drawBehind {
        val inset = LineInset.toPx()
        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - inset else inset
        drawLine(
            color,
            Offset(x, LineTop.toPx()),
            Offset(x, size.height),
            strokeWidth = LineWidth.toPx(),
        )
    }

/** One record on the history timeline. */
@Composable
internal fun HistoryRow(
    record: Record,
    today: LocalDate,
    last: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val done = record.action == Action.DONE
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .then(if (last) Modifier else Modifier.lineToNext(colors.outlineVariant))
            .testTag("history-${record.dueDate}"),
    ) {
        Icon(
            painterResource(if (done) R.drawable.ic_check_circle else R.drawable.ic_skip_circle),
            contentDescription = null,
            tint = if (done) colors.primary else colors.outline,
            modifier = Modifier.size(24.dp),
        )
        Column(Modifier.padding(start = 16.dp, bottom = 20.dp)) {
            Text(
                stringResource(
                    if (done) R.string.done_on else R.string.skipped_on,
                    shortDate(record.actedDate, today),
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.due_on, shortDate(record.dueDate, today)),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            if (record.remark.isNotEmpty()) {
                val style = MaterialTheme.typography.bodyMedium
                Text(record.remark, Modifier.widthIn(max = readingWidth(style)), style = style)
            }
        }
    }
}

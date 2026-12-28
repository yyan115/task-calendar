package app.taskcalendar.ui.calendar

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.taskcalendar.data.CalendarData
import java.time.LocalDate
import java.time.YearMonth

/** The months, one page each. Swiping to another month moves the anchor. */
@Composable
internal fun MonthPager(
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
            if (YearMonth.from(currentAnchor) != month) report(currentAnchor.inMonth(month))
        }
    }
    WeekdayRow(large)
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
        MonthGrid(monthOf(page), data, today, selected, onDay, addSpace)
    }
}

@Composable
private fun WeekdayRow(large: Boolean) {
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
}

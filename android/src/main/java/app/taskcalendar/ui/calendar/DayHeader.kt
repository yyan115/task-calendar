package app.taskcalendar.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.taskcalendar.R
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.longDate
import app.taskcalendar.ui.theme.LocalItemTones
import java.time.LocalDate
import java.time.format.TextStyle

/** The single action that a screen reader offers on an element. */
internal fun SemanticsPropertyReceiver.opens(
    label: String,
    open: () -> Unit,
) {
    customActions =
        listOf(
            CustomAccessibilityAction(label) {
                open()
                true
            },
        )
}

/** The weekday and the number of a date. In the week view a tap opens the day. */
@Composable
internal fun DayHeader(
    date: LocalDate,
    today: LocalDate,
    week: Boolean,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    val large = LocalDensity.current.fontScale > LARGE_TEXT
    val open = stringResource(R.string.open_day)
    val description = longDate(date, today)
    val style = if (large) TextStyle.NARROW else TextStyle.SHORT
    val tapped =
        if (week) Modifier.pointerInput(date) { detectTapGestures { onDay(date) } } else Modifier
    Column(
        modifier
            .then(tapped)
            .clearAndSetSemantics {
                contentDescription = description
                testTag = "header-$date"
                if (week) opens(open) { onDay(date) }
            }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            date.dayOfWeek.getDisplayName(style, Display.locale),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        HeaderNumber(date.dayOfMonth, date == today)
    }
}

@Composable
private fun HeaderNumber(
    number: Int,
    today: Boolean,
) {
    val tone = LocalItemTones.current.today
    // The circle grows with the number inside it.
    val circle = max(32.dp, lineHeightOf(MaterialTheme.typography.titleSmall) + 8.dp)
    Box(
        Modifier
            .size(circle)
            .background(if (today) tone.container else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            number.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
            color = if (today) tone.content else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

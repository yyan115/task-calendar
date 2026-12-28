package app.taskcalendar.ui.calendar

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/**
 * The style of the names and counts inside the cells of the calendar. Without the letter spacing of
 * the label style, a narrow cell shows more of a name.
 */
@Composable
internal fun cellTextStyle(): TextStyle =
    MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)

/**
 * The height of one line of text in [style], measured. With large text the system scales a line
 * height and a font size by different amounts, and a line of text keeps the proportion of its
 * style, so the line height of a style converted to dp is not the height that a line takes.
 */
@Composable
internal fun lineHeightOf(style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, style) {
        with(density) {
            measurer
                .measure("0", style)
                .size.height
                .toDp()
        }
    }
}

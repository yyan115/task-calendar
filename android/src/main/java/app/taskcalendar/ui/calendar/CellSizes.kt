package app.taskcalendar.ui.calendar

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/** The width of a letter of a name, as a share of the font size. */
private const val LETTER_WIDTH = 0.55f

/** The width of a character of a count, which is a digit or a plus sign. */
private const val DIGIT_WIDTH = 0.62f

/** A cell with room for fewer letters than this shows dots. */
private const val FEWEST_LETTERS = 4f

private val MinimumRow = 48.dp

/** How much of a day fits in one cell of the month. */
internal data class CellSizes(
    val rowHeight: Dp,
    val numberSize: Dp,
    /** How many names fit under the day number. */
    val capacity: Int,
    val dots: Boolean,
    /** The room beside the day number. */
    private val beside: Dp,
    private val character: Dp,
) {
    /**
     * With room for one line only, as in landscape, the first name stays and the count of the rest
     * moves beside the day number.
     */
    fun countBeside(items: Int): Boolean {
        val oneLine = !dots && capacity == 1
        return oneLine && items > 1 && beside >= character * "+${items - 1}".length
    }

    /** How many of the day's items are named. */
    fun names(items: Int): Int =
        when {
            items <= capacity -> items
            countBeside(items) -> 1
            else -> capacity - 1
        }
}

/** Sizes follow the font size, so large text gets fewer names instead of clipped ones. */
@Composable
internal fun cellSizes(
    maxWidth: Dp,
    maxHeight: Dp,
): CellSizes {
    val density = LocalDensity.current
    val chipStyle = cellTextStyle()
    val chipLine = lineHeightOf(chipStyle) + 2.dp
    val numberSize = max(24.dp, lineHeightOf(MaterialTheme.typography.bodyMedium) + 4.dp)
    // The smallest row holds the day number and one name, with 1dp to spare when sizes round to
    // pixels.
    val smallest = max(MinimumRow, numberSize + chipLine + 9.dp)
    val rowHeight = max(maxHeight / WEEKS_SHOWN, smallest)
    val capacity = ((rowHeight - numberSize - 6.dp) / (chipLine + 2.dp)).toInt().coerceAtLeast(0)
    val cellWidth = maxWidth / DAYS_IN_WEEK
    val fontSize = chipStyle.fontSize
    val letters =
        with(density) { (cellWidth - 8.dp).toPx() / (fontSize.toPx() * LETTER_WIDTH) }
    return CellSizes(
        rowHeight = rowHeight,
        numberSize = numberSize,
        capacity = capacity,
        dots = letters < FEWEST_LETTERS || capacity == 0,
        beside = (cellWidth - numberSize) / 2,
        character = with(density) { (fontSize.toPx() * DIGIT_WIDTH).toDp() },
    )
}

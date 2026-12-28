package app.taskcalendar.ui.theme

import androidx.compose.ui.graphics.Color

private const val OPAQUE = 0xFF000000

internal fun c(rgb: Long) = Color(OPAQUE or rgb)

/** The colour roles of a palette in one of light and dark. */
internal data class Spec(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    /** The colour of events. Tasks use the primary colour. */
    val event: Color,
    val onEvent: Color,
    val eventContainer: Color,
    val onEventContainer: Color,
    /** From the page to the highest surface. */
    val background: Color,
    val lowest: Color,
    val low: Color,
    val container: Color,
    val high: Color,
    val highest: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val inversePrimary: Color,
)

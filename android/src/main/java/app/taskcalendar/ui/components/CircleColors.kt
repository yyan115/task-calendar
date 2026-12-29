package app.taskcalendar.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The colour of the ring and its fill, and of the tick on the fill. */
@Immutable
data class CircleColors(
    val ring: Color,
    val tick: Color,
)

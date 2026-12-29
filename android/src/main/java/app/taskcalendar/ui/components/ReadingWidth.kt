package app.taskcalendar.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

/** A paragraph wider than this many ems runs past 75 characters a line. */
private const val READING_EMS = 32

/** The widest that a paragraph in [style] may be, so that its lines stay short enough to follow. */
@Composable
fun readingWidth(style: TextStyle): Dp =
    with(LocalDensity.current) { (style.fontSize * READING_EMS).toDp() }

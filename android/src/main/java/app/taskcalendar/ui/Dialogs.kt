package app.taskcalendar.ui

import androidx.compose.ui.window.DialogProperties

/**
 * For a dialog with a text field, together with Modifier.safeDrawingPadding(). A dialog window does
 * not move for the keyboard by itself, which would leave its buttons underneath.
 */
fun typingDialog(dismissOnClickOutside: Boolean = true, usePlatformDefaultWidth: Boolean = true) = DialogProperties(
    dismissOnClickOutside = dismissOnClickOutside,
    usePlatformDefaultWidth = usePlatformDefaultWidth,
    decorFitsSystemWindows = false,
)

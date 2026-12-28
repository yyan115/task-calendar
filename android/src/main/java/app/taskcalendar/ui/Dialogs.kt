package app.taskcalendar.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val ShortHeight = 480.dp

/** True when the window is too low for spacious dialogs, as with a phone on its side. */
@Composable
fun shortWindow(): Boolean =
    with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height
            .toDp()
    } < ShortHeight

/** The buttons under a dialog. */
@Immutable
data class DialogButtons(
    val confirm: @Composable () -> Unit,
    val dismiss: @Composable () -> Unit,
)

/**
 * A dialog with a text field. Its window covers the screen, so that it is told where the keyboard
 * is and stays above it. The window of an ordinary dialog is not always told, which leaves its
 * buttons underneath.
 *
 * [content] scrolls, so it must not scroll itself. The buttons always stay in view. On a low window
 * the title scrolls with the text, because a phone on its side has little room beside the keyboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypingDialog(
    onDismiss: () -> Unit,
    buttons: DialogButtons,
    title: String? = null,
    dismissOnClickOutside: Boolean = true,
    content: @Composable () -> Unit,
) {
    val short = shortWindow()
    val outside by rememberUpdatedState { if (dismissOnClickOutside) onDismiss() }
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { outside() } }
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = if (short) 4.dp else 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            DialogCard(short, title, buttons, content)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogCard(
    short: Boolean,
    title: String?,
    buttons: DialogButtons,
    content: @Composable () -> Unit,
) {
    Surface(
        // Taps on the card do not reach the area around it.
        modifier =
            Modifier.widthIn(min = 280.dp, max = 560.dp).pointerInput(Unit) {
                detectTapGestures { }
            },
        shape = AlertDialogDefaults.shape,
        color = AlertDialogDefaults.containerColor,
        tonalElevation = AlertDialogDefaults.TonalElevation,
    ) {
        val edge = if (short) 4.dp else 24.dp
        Column(Modifier.padding(horizontal = 24.dp, vertical = edge)) {
            if (!short) DialogTitle(title)
            // Takes what the buttons leave.
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            ) {
                if (short) DialogTitle(title)
                content()
            }
            FlowRow(
                Modifier.align(Alignment.End).padding(top = if (short) 0.dp else 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                buttons.dismiss()
                buttons.confirm()
            }
        }
    }
}

@Composable
private fun DialogTitle(title: String?) {
    if (title == null) return
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(bottom = 16.dp).semantics { heading() },
    )
}

/**
 * Keeps a text field in view of a scrolling dialog while the keyboard opens and the dialog shrinks.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.inViewWhileTyping(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboard) {
        if (focused) requester.bringIntoView()
    }
    return bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused }
}

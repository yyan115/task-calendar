package app.taskcalendar

import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice

/** How long one tap on a field is given to open the keyboard. */
private const val KEYBOARD_MILLIS = 3_000L

/** A screen is at rest once no event arrives for this long. */
internal const val QUIET_MILLIS = 700L
internal const val QUIET_LIMIT_MILLIS = 10_000L

val device: UiDevice get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

/** The system lets the test host the widget of the app. */
fun allowWidgetBinding() {
    val _ = shell("appwidget grantbind --package ${context.packageName} --user 0")
}

/** Waits for a movement that the test framework does not track, such as a page sliding in. */
fun App.settle() {
    waitForIdle()
    InstrumentationRegistry
        .getInstrumentation()
        .uiAutomation
        .waitForIdle(QUIET_MILLIS, QUIET_LIMIT_MILLIS)
    waitForIdle()
}

fun App.back() {
    device.pressBack()
    waitForIdle()
}

/**
 * Taps a field until the keyboard is open. A window that has just opened may not take a tap yet.
 */
fun App.openKeyboard(field: SemanticsNodeInteraction) {
    val _ =
        waitFor("the keyboard") {
            tapOnScreen(field)
            poll(KEYBOARD_MILLIS) { keyboardWindow() }
        }
    settle()
}

/**
 * Taps the middle of a node through the system, as a finger would, so that the window of the node
 * takes the input focus. A tap that the test framework hands to the view does not do that.
 */
private fun App.tapOnScreen(target: SemanticsNodeInteraction) {
    val node = awaitStill(target).fetchSemanticsNode()
    // The view knows where its window is now. Compose can hold an older place of a dialog that
    // moved, and every tap would miss the field.
    val corner = IntArray(2)
    val window = checkNotNull(node.root) { "The field is in no window" }
    (window as ViewRootForTest).view.getLocationOnScreen(corner)
    val middle = node.boundsInRoot.center
    val _ = device.click((corner[0] + middle.x).toInt(), (corner[1] + middle.y).toInt())
}

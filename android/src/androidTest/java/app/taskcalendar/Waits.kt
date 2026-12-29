package app.taskcalendar

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.IntSize
import androidx.test.platform.app.InstrumentationRegistry

private const val WAIT_MILLIS = 45_000L
private const val POLL_MILLIS = 100L

/** How long a screen or the data may take to show a change. */
private const val TIMEOUT_MILLIS = 10_000L

/** A node is at rest after this many samples in the same place, or after the limit. */
private const val STILL_SAMPLES = 3
private const val STILL_INTERVAL_MILLIS = 50L
private const val STILL_ATTEMPTS = 100

/** A screen is at rest once no event arrives for this long. */
internal const val QUIET_MILLIS = 700L
internal const val QUIET_LIMIT_MILLIS = 10_000L

/** How long one tap on a field is given to open the keyboard. */
private const val KEYBOARD_MILLIS = 3_000L

@OptIn(ExperimentalTestApi::class)
fun App.await(matcher: SemanticsMatcher) = waitUntilAtLeastOneExists(matcher, TIMEOUT_MILLIS)

fun App.until(condition: () -> Boolean) = waitUntil(TIMEOUT_MILLIS, condition)

fun App.awaitTag(tag: String) = await(hasTestTag(tag))

fun App.awaitText(text: String) = await(hasText(text))

/**
 * Waits until a node stays where it is. A window that opens, a keyboard that slides in and system
 * bars that arrive late all move the content, and a tap at the old place would miss the target.
 */
fun App.awaitStill(target: SemanticsNodeInteraction): SemanticsNodeInteraction {
    var last: Pair<Offset, IntSize>? = null
    var samples = 0
    // A node that never rests is tapped where it is once the attempts are used up.
    for (_ in 0 until STILL_ATTEMPTS) {
        if (samples >= STILL_SAMPLES) break
        waitForIdle()
        val node = target.fetchSemanticsNode()
        val now = node.layoutInfo.coordinates.positionOnScreen() to node.size
        samples = if (now == last) samples + 1 else 0
        last = now
        SystemClock.sleep(STILL_INTERVAL_MILLIS)
    }
    return target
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

/** Asks until there is an answer, or null when the time is up. */
fun <T : Any> poll(
    timeoutMillis: Long = WAIT_MILLIS,
    probe: () -> T?,
): T? {
    val end = SystemClock.elapsedRealtime() + timeoutMillis
    var answer = probe()
    for (_ in 0 until timeoutMillis / POLL_MILLIS) {
        if (answer != null || SystemClock.elapsedRealtime() >= end) break
        SystemClock.sleep(POLL_MILLIS)
        answer = probe()
    }
    return answer
}

fun <T : Any> waitFor(
    what: String,
    timeoutMillis: Long = WAIT_MILLIS,
    probe: () -> T?,
): T = checkNotNull(poll(timeoutMillis, probe)) { "Timed out waiting for $what" }

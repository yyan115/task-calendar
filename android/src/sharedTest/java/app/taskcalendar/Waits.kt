package app.taskcalendar

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.IntSize
import java.util.concurrent.TimeUnit

private const val WAIT_MILLIS = 45_000L
private const val POLL_MILLIS = 100L

/** How long a screen or the data may take to show a change. */
private const val TIMEOUT_MILLIS = 10_000L

/** A node is at rest after this many samples in the same place, or after the limit. */
private const val STILL_SAMPLES = 3
private const val STILL_INTERVAL_MILLIS = 50L
private const val STILL_ATTEMPTS = 100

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

/**
 * Asks until there is an answer, or null when the time is up. The time is that of the machine,
 * because Robolectric holds the clock of Android still.
 */
fun <T : Any> poll(
    timeoutMillis: Long = WAIT_MILLIS,
    probe: () -> T?,
): T? {
    val end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis)
    var answer = probe()
    for (_ in 0 until timeoutMillis / POLL_MILLIS) {
        if (answer != null || System.nanoTime() >= end) break
        Thread.sleep(POLL_MILLIS)
        answer = probe()
    }
    return answer
}

fun <T : Any> waitFor(
    what: String,
    timeoutMillis: Long = WAIT_MILLIS,
    probe: () -> T?,
): T = checkNotNull(poll(timeoutMillis, probe)) { "Timed out waiting for $what" }

package app.taskcalendar

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.ui.calendarTitles
import java.time.LocalDate
import java.time.YearMonth

/** The clicks wait for their target, which may follow the first load of the data. */
fun App.click(text: String) {
    awaitText(text)
    val _ = awaitStill(onNodeWithText(text)).performClick()
}

fun App.clickTag(tag: String) {
    awaitTag(tag)
    val _ = awaitStill(onNodeWithTag(tag)).performClick()
}

fun App.clickDescription(description: String) {
    await(hasContentDescription(description))
    val _ = awaitStill(onNodeWithContentDescription(description)).performClick()
}

private const val FLICK_STEPS = 10
private const val FLICK_STEP_MILLIS = 8L

/**
 * A quick upward flick. Its events are stamped a few milliseconds apart however long the device
 * takes to accept them, because the launcher goes home only for a swipe that was fast.
 */
fun flick(
    x: Int,
    from: Int,
    to: Int,
) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val down = SystemClock.uptimeMillis()

    fun send(
        action: Int,
        step: Int,
    ) {
        val y = from + (to - from) * step / FLICK_STEPS.toFloat()
        val time = down + step * FLICK_STEP_MILLIS
        val event = MotionEvent.obtain(down, time, action, x.toFloat(), y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        check(automation.injectInputEvent(event, true)) { "The touch was not taken" }
        event.recycle()
    }
    send(MotionEvent.ACTION_DOWN, 0)
    (1..FLICK_STEPS).forEach { send(MotionEvent.ACTION_MOVE, it) }
    send(MotionEvent.ACTION_UP, FLICK_STEPS)
}

fun App.back() {
    device.pressBack()
    waitForIdle()
}

fun App.openTab(name: String) = clickTag("tab-$name")

/**
 * The header of the calendar shows the longest title that fits, so any of them may be on screen.
 */
fun App.assertTitle(
    first: LocalDate,
    last: LocalDate = first,
) {
    val titles = calendarTitles(first, last).map { hasText(it) }
    onNodeWithTag("month-title").assert(titles.reduce { any, next -> any or next })
}

fun App.assertTitle(month: YearMonth) = assertTitle(month.atDay(1), month.atEndOfMonth())

/** Opens the list of a day from the month view, changing month when needed. */
fun App.openDay(date: LocalDate) {
    awaitTag("month-title")
    awaitTag("day-$date")
    // On a short screen the month scrolls, and its last weeks start out of sight.
    val inScroll = hasTestTag("day-$date") and hasAnyAncestor(hasScrollAction())
    if (onAllNodes(inScroll).fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithTag("day-$date").performScrollTo()
    }
    clickTag("day-$date")
    awaitTag("day-list")
}

/** Closes the list of a day. Wide screens show it beside the month, with nothing to close. */
fun App.closeDay() {
    if (onAllNodesWithTag("day-sheet").fetchSemanticsNodes().isNotEmpty()) back()
}

/** Fills the new entry form that is open and saves it. */
fun App.fillAndSave(
    title: String,
    type: String = "Task",
    repeat: String? = null,
) {
    awaitTag("title")
    onNodeWithTag("title").performTextInput(title)
    click(type)
    if (repeat != null) {
        onNodeWithTag("repeat").performScrollTo().performClick()
        click(repeat)
        click("OK")
    }
    click("Save")
    // Saving finishes after the editor closes.
    until { data().entries.any { it.title == title } }
}

fun App.add(
    title: String,
    type: String = "Task",
    repeat: String? = null,
) {
    await(hasContentDescription("Add"))
    clickDescription("Add")
    fillAndSave(title, type, repeat)
}

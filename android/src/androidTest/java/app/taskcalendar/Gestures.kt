package app.taskcalendar

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry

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

package app.taskcalendar.benchmark

import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

const val APP = "app.taskcalendar"

private const val WAIT_MILLIS = 10_000L
private const val PAGES = 3
private const val SWIPE_SHARE = 0.8f

/** Starts the app, lets it show notifications and leaves the page of the first start. */
fun MacrobenchmarkScope.openCalendar() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val _ = device.executeShellCommand("pm grant $APP android.permission.POST_NOTIFICATIONS")
    }
    pressHome()
    startActivityAndWait()
    device.wait(Until.findObject(By.text("Continue")), WAIT_MILLIS / 2)?.click()
    checkNotNull(device.wait(Until.findObject(By.text("Schedule")), WAIT_MILLIS)) {
        "The calendar did not open"
    }
}

/** Moves through some months and back, which draws the calendar. */
fun MacrobenchmarkScope.turnPages() {
    val screen = device.findObject(By.pkg(APP).depth(0))
    screen.setGestureMargin(device.displayWidth / PAGES)
    repeat(PAGES) {
        screen.swipe(Direction.LEFT, SWIPE_SHARE)
        device.waitForIdle()
    }
    repeat(PAGES) {
        screen.swipe(Direction.RIGHT, SWIPE_SHARE)
        device.waitForIdle()
    }
}

/** Opens the list of what is due and returns to the calendar. */
fun MacrobenchmarkScope.visitSchedule() {
    device.findObject(By.text("Schedule")).click()
    device.waitForIdle()
    device.findObject(By.text("Calendar")).click()
    device.waitForIdle()
}

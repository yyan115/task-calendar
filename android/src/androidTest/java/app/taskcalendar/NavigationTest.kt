package app.taskcalendar

import android.content.Intent
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** How Android stores the gesture navigation type. */
private const val GESTURES = 2
private const val SWIPE_STEPS = 10

/** The system's own ways back work on every screen. */
@RunWith(AndroidJUnit4::class)
class NavigationTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    @Before
    fun openAnEntry() {
        runBlocking {
            val _ = container.repository.create(draft("Water plants"))
        }
        app.openTab("SCHEDULE")
        // Waits for the list, so that the tap does not land on the calendar that is leaving.
        app.awaitTag("schedule-list")
        app.clickTag("row-Water plants")
        app.awaitTag("detail")
    }

    @Test
    fun backButtonReturns() {
        app.back()
        app.awaitTag("schedule-list")
    }

    @Test
    fun backGestureReturns() {
        val mode = Settings.Secure.getInt(context.contentResolver, "navigation_mode")
        assertEquals("Run this test under gesture navigation", GESTURES, mode)
        val width = device.displayWidth
        val height = device.displayHeight
        app.settle()
        val _ = device.swipe(0, height / 2, width / 2, height / 2, SWIPE_STEPS)
        app.awaitTag("schedule-list")

        // The gesture from the bottom edge goes to the home screen, and the app keeps its page.
        val _ = device.swipe(width / 2, height - 1, width / 2, height / 2, SWIPE_STEPS)
        val _ =
            waitFor("the home screen") {
                true.takeIf { device.currentPackageName != context.packageName }
            }
        val launch =
            checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        app.awaitTag("schedule-list")
    }
}

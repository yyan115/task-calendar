package app.taskcalendar

import android.app.KeyguardManager
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TYPED = "Half typed"

/** What a person typed is still there after the phone did something else. */
@RunWith(AndroidJUnit4::class)
class LifecycleTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    @Before
    fun typeATitle() {
        app.clickDescription("Add")
        app.awaitTag("title")
        app.onNodeWithTag("title").performTextInput(TYPED)
        // The test draws a frame only when it looks. The title is on the screen before the device
        // is touched, as it is for a person who types.
        app.onNodeWithTag("title").assertTextContains(TYPED)
    }

    @After
    fun wakeThePhone() {
        device.wakeUp()
        val _ = shell("wm dismiss-keyguard")
        val _ = shell("locksettings set-disabled true")
        device.unfreezeRotation()
    }

    /** The state of the activity, or null while it is on the way to another one. */
    private fun state(): Lifecycle.State? =
        runCatching { app.activityRule.scenario.state }.getOrNull()

    private fun stillTyped() {
        val _ = waitFor("the app in front") { true.takeIf { state() == Lifecycle.State.RESUMED } }
        app.awaitTag("title")
        app.onNodeWithTag("title").assertTextContains(TYPED)
    }

    private fun awaitAway() {
        val _ =
            waitFor("the app to leave the front") {
                state()?.takeIf { it != Lifecycle.State.RESUMED }
            }
    }

    private fun bringBack() {
        val _ =
            shell(
                "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER " +
                    "-n ${context.packageName}/.ui.MainActivity",
            )
    }

    @Test
    fun returnsFromTheBackground() {
        val _ = device.pressHome()
        awaitAway()
        bringBack()
        stillTyped()
    }

    @Test
    fun resumesAfterSleep() {
        device.sleep()
        awaitAway()
        device.wakeUp()
        val _ = shell("wm dismiss-keyguard")
        stillTyped()
    }

    @Test
    fun resumesAfterLock() {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val _ = shell("locksettings set-disabled false")
        device.sleep()
        awaitAway()
        device.wakeUp()
        val _ = waitFor("the lock screen") { true.takeIf { keyguard.isKeyguardLocked } }
        val _ = shell("wm dismiss-keyguard")
        stillTyped()
    }

    @Test
    fun keepsStateAcrossRotations() {
        device.setOrientationLeft()
        stillTyped()
        device.setOrientationRight()
        device.setOrientationNatural()
        stillTyped()
        // Turns that follow one another before the screen has settled.
        device.setOrientationLeft()
        device.setOrientationNatural()
        device.setOrientationRight()
        device.setOrientationNatural()
        stillTyped()
    }
}

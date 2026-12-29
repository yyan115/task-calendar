package app.taskcalendar

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The rows that ask for what the app needs, while it has not been allowed. The permission for
 * notifications is named in the tests of Android 13 and later only, and the question about the
 * battery is the one that the app asks.
 */
@RunWith(AndroidJUnit4::class)
@SuppressLint("InlinedApi", "BatteryLife")
class PermissionsTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app, onboarded = false)

    private fun refuseNotifications() {
        shadowOf(app.activity.application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun startedAction(): String? {
        var action: String? = null
        app.activityRule.scenario.onActivity { action = shadowOf(it).nextStartedActivity?.action }
        return action
    }

    /**
     * Answers the question of the system about notifications. The system answers through this
     * method, which apps no longer override.
     */
    @Suppress("DEPRECATION")
    private fun answer(granted: Boolean) {
        app.waitForIdle()
        // The question of the system counts as a started activity, which is taken off first.
        assertEquals("android.content.pm.action.REQUEST_PERMISSIONS", startedAction())
        app.activityRule.scenario.onActivity { activity ->
            val asked = assertNotNull(shadowOf(activity).lastRequestedPermission)
            val result =
                if (granted) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
            activity.onRequestPermissionsResult(
                asked.requestCode,
                asked.requestedPermissions,
                intArrayOf(result),
            )
        }
    }

    private fun allow(row: String) {
        val button = hasText("Allow") and hasAnyAncestor(hasTestTag(row))
        app.await(button)
        val _ = app.awaitStill(app.onNode(button)).performClick()
    }

    private fun startAgain() {
        app.activityRule.scenario.recreate()
        app.waitForIdle()
    }

    @Test
    fun aRefusedQuestionOpensTheSettingsOfTheSystem() {
        refuseNotifications()
        startAgain()
        allow("permission-notifications")
        answer(granted = false)
        app.waitForIdle()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, startedAction())
    }

    @Test
    fun aGrantedQuestionOpensNothing() {
        refuseNotifications()
        startAgain()
        allow("permission-notifications")
        shadowOf(app.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        answer(granted = true)
        app.waitForIdle()
        assertEquals(null, startedAction())
    }

    @Test
    fun unrestrictedBatteryIsAskedOfTheSystem() {
        allow("permission-battery")
        app.waitForIdle()
        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, startedAction())
    }

    @Test
    fun aPhoneWithoutThatSettingsPageStaysOnThisOne() {
        shadowOf(app.activity.application).checkActivities(true)
        allow("permission-battery")
        app.awaitTag("first-run")
        assertEquals(null, startedAction())
    }

    @Test
    fun everythingAllowedSkipsTheFirstPage() {
        val power = context.getSystemService(PowerManager::class.java)
        shadowOf(power).setIgnoringBatteryOptimizations(context.packageName, true)
        startAgain()
        app.awaitTag("tab-CALENDAR")
        app.onAllNodesWithTag("first-run").assertCountEquals(0)
    }

    @Test
    @Config(sdk = [31])
    fun android12OpensTheSettingsForNotifications() {
        val manager = context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationsEnabled(false)
        startAgain()
        allow("permission-notifications")
        app.waitForIdle()
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, startedAction())
        shadowOf(manager).setNotificationsEnabled(true)
    }

    @Test
    @Config(sdk = [31])
    fun android12AlsoAsksForAlarmsAtExactTimes() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        startAgain()
        allow("permission-alarms")
        app.waitForIdle()
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, startedAction())
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }
}

package app.taskcalendar

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import app.taskcalendar.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule

typealias App = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

/** Android 13 added the permission. Earlier versions allow notifications. */
fun notificationPermission(): TestRule =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        TestRule { base, _ -> base }
    }

/** Notifications allowed, no data, then the app. */
fun appRules(
    app: App,
    onboarded: Boolean = true,
): TestRule =
    RuleChain
        .outerRule(notificationPermission())
        .around(
            object : ExternalResource() {
                override fun before() = reset(onboarded)
            },
        ).around(app)

fun createApp(): App = createAndroidComposeRule<MainActivity>()

fun data() = runBlocking { container.repository.snapshot() }

val device: UiDevice get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

package app.taskcalendar

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What is typed on the server page survives leaving it and recreating the screen. */
@RunWith(AndroidJUnit4::class)
class ServerStateTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    @Test
    fun typedServerAddressSurvivesTabsAndRecreation() {
        app.openTab("SETTINGS")
        app.clickTag("settings-server")
        app.onNodeWithTag("address").performTextInput("https://calendar.example.org")
        app.openTab("SCHEDULE")
        app.openTab("SETTINGS")
        app.onNodeWithTag("address").assertTextContains("https://calendar.example.org")
        app.activityRule.scenario.recreate()
        app.waitForIdle()
        app.awaitTag("address")
        app.onNodeWithTag("address").assertTextContains("https://calendar.example.org")
    }
}

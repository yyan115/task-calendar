package app.taskcalendar

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

/** The first start asks for permissions and for nothing else. */
@RunWith(AndroidJUnit4::class)
class FirstRunTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app, onboarded = false)

    @Test
    fun theFirstStartAsksForPermissionsAndThenShowsTheCalendar() {
        app.awaitTag("first-run")
        app.awaitTag("permission-notifications")
        app.awaitTag("permission-battery")
        // Each permission says why the app asks for it.
        assertShown(R.string.permission_notifications_text)
        assertShown(R.string.permission_battery_text)
        // The server is an addition that is set up in Settings, so the first page does not
        // mention it.
        app.onAllNodes(hasText("server", substring = true, ignoreCase = true)).assertCountEquals(0)
        app.clickTag("continue")
        app.awaitTag("tab-CALENDAR")
        assertTrue(container.settings.permissionsShown.value)
    }

    @Test
    fun theFirstPageFitsTheScreen() {
        app.awaitTag("first-run")
        val screen = ScreenRules(app)
        screen.check("first-run")
        assertTrue(screen.violations.isEmpty(), screen.violations.joinToString("\n"))
    }

    private fun assertShown(text: Int) {
        val _ = app.onNodeWithText(context.getString(text)).assertExists()
    }
}

package app.taskcalendar

import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.ui.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

private const val SMALL_WINDOW = 400
private const val LONG_LINE = "Every word of this line stands in one row that goes on and on. "

/** Screens that break the screen rules, which the rules must report. */
@RunWith(AndroidJUnit4::class)
class ScreenRulesFaultsTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    /** Changes the screen and returns what the rules then find on it. */
    private fun violationsAfter(change: (MainActivity) -> Unit): List<String> {
        app.activityRule.scenario.onActivity(change)
        app.waitForIdle()
        val found = ScreenRules(app)
        found.check("planted")
        return found.violations
    }

    @Test
    fun textLinesStayReadable() {
        val found =
            violationsAfter { activity ->
                activity.setContent {
                    val scroll = Modifier.horizontalScroll(rememberScrollState())
                    Text(LONG_LINE.repeat(2), scroll, softWrap = false)
                }
            }
        assertTrue(found.any { "line longer than" in it }, found.joinToString())
    }

    @Test
    fun fillsTheWindow() {
        val found = violationsAfter { it.window.setLayout(SMALL_WINDOW, SMALL_WINDOW) }
        assertTrue(found.any { "in a window of" in it }, found.joinToString())
    }
}

package app.taskcalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

/** The page of the first start fits the screen, with everything in reach. */
@RunWith(AndroidJUnit4::class)
class FirstRunScreenTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app, onboarded = false)

    @Test
    fun theFirstPageFitsTheScreen() {
        app.awaitTag("first-run")
        val screen = ScreenRules(app)
        screen.check("first-run")
        assertTrue(screen.violations.isEmpty(), screen.violations.joinToString("\n"))
    }
}

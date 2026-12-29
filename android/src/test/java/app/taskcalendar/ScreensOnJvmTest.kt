package app.taskcalendar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertFalse

/** Layouts and drawings that the small screen of the other tests does not reach. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensOnJvmTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    /** Draws a part of the screen, which runs what draws the circles, the lines and the icons. */
    private fun draw(tag: String): Bitmap =
        app.onNodeWithTag(tag).captureToImage().asAndroidBitmap()

    /** Acts on a control without a touch, so no ripple of the system is left to draw. */
    private fun activate(matcher: SemanticsMatcher) {
        app.await(matcher)
        app.onNode(matcher).performSemanticsAction(SemanticsActions.OnClick)
        app.waitForIdle()
    }

    private fun seed() {
        runBlocking {
            val _ = container.repository.create(draft("Water plants", date = today))
            val meeting = draft("Meeting", date = today).copy(startTime = LocalTime.of(9, 0))
            val _ = container.repository.create(meeting)
        }
    }

    @Test
    fun aDoneTaskIsDrawnWithAFilledCircle() {
        seed()
        app.openDay(today)
        app.awaitTag("row-Water plants")
        val open = draw("row-Water plants")
        activate(hasContentDescription("Mark Water plants as done"))
        app.awaitText("Marked as done")
        app.waitForIdle()
        assertFalse(
            open.sameAs(draw("row-Water plants")),
            "the row looks the same with the task done",
        )
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun aWideScreenHasARailAndTheDayBesideTheMonth() {
        seed()
        app.awaitTag("rail")
        app.awaitTag("row-Water plants")
        app.openTab("SCHEDULE")
        app.awaitTag("schedule-list")
        app.openTab("SETTINGS")
        app.awaitTag("settings")
        app.openTab("CALENDAR")
        app.clickDescription("Add")
        app.awaitTag("title")
    }

    @Test
    fun theWeekAndDayViewsAreDrawnWithTheirHours() {
        seed()
        activate(hasTestTag("view-menu"))
        activate(hasTestTag("view-week"))
        app.awaitTag("week-view")
        val week = draw("week-view")
        activate(hasContentDescription("Next week"))
        activate(hasContentDescription("Previous week"))
        activate(hasTestTag("view-menu"))
        activate(hasTestTag("view-day"))
        activate(hasContentDescription("Next day"))
        activate(hasContentDescription("Previous day"))
        assertFalse(week.sameAs(draw("day-view")), "the day looks like the week")
        app.onNodeWithContentDescription("View").assertExists()
        activate(hasTestTag("view-menu"))
        activate(hasTestTag("view-month"))
        app.onNodeWithTag("month-title").assertExists()
    }
}

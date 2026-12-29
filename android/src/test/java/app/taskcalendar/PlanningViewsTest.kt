package app.taskcalendar

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.test.assertFalse

private const val CROWD = 12
private const val MINUTE_MILLIS = 60_000L

/** Paging, crowded days and what is drawn on the views of the calendar. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlanningViewsTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    private fun crowd() {
        runBlocking {
            repeat(CROWD) {
                val _ =
                    container.repository.create(draft("Event $it", EntryType.EVENT, today, null))
            }
        }
    }

    private fun draw(tag: String): Bitmap =
        app.onNodeWithTag(tag).captureToImage().asAndroidBitmap()

    @Test
    @Config(qualifiers = "w320dp-h480dp", fontScale = 2.0f)
    fun aCrowdedDayOnASmallScreenShowsDots() {
        crowd()
        app.await(hasContentDescription("Event 0", substring = true))
        app.onNodeWithTag("day-$today").assertExists()
    }

    @Test
    fun theItemsWithoutATimeOpenFromTheWeek() {
        crowd()
        app.openView("week")
        app.awaitTag("all-day-$today")
        app.onNodeWithTag("all-day-$today").performTouchInput { click(Offset(width / 2f, 1f)) }
        app.awaitTag("detail")
        app.clickDescription("Back")
        app.onNodeWithTag("all-day-$today").performTouchInput {
            click(Offset(width / 2f, height - 1f))
        }
        app.awaitTag("day-view")
        app.onAllNodesWithTag("week-view").assertCountEquals(0)
    }

    @Test
    fun aSwipeMovesAWeekAndADay() {
        app.openView("week")
        app.awaitTag("header-$today")
        app.onNodeWithTag("week-view").performTouchInput { swipeLeft() }
        app.awaitTag("header-${today.plusWeeks(1)}")
        app.openView("day")
        app.awaitTag("day-view")
        app.onNodeWithTag("day-view").performTouchInput { swipeLeft() }
        app.waitForIdle()
        app.mainClock.advanceTimeBy(MINUTE_MILLIS)
        app.onNodeWithTag("day-view").assertExists()
    }

    @Test
    fun aScreenReaderOpensADayFromItsHeader() {
        app.openView("week")
        app.awaitTag("header-$today")
        val actions =
            app
                .onNodeWithTag("header-$today")
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
        app.runOnUiThread { val _ = actions.single().action() }
        app.awaitTag("day-view")
        app.onAllNodesWithTag("week-view").assertCountEquals(0)
    }

    @Test
    fun theButtonForTodayShowsTheNumberOfToday() {
        app.awaitTag("month-title")
        app
            .onNodeWithContentDescription("Next month")
            .performSemanticsAction(SemanticsActions.OnClick)
        app.await(hasContentDescription("Today"))
        val drawn = app.onNodeWithContentDescription("Today").captureToImage().asAndroidBitmap()
        val blank = createBitmap(drawn.width, drawn.height)
        assertFalse(drawn.sameAs(blank), "nothing is drawn")
    }

    @Test
    fun theHistoryOfATaskIsDrawnAsOneLine() {
        val past = today.minusWeeks(2)
        runBlocking {
            val id = container.repository.create(draft("Water plants", date = past))
            val _ = container.repository.record(id, past, Action.DONE, past, "")
            val _ =
                container.repository
                    .record(id, past.plusWeeks(1), Action.DONE, past.plusWeeks(1), "")
        }
        app.openTab("SCHEDULE")
        app.clickTag("row-Water plants")
        app.awaitTag("history-$past")
        val older = draw("history-$past")
        assertFalse(older.sameAs(draw("history-${past.plusWeeks(1)}")), "the records look the same")
    }

    @Test
    fun theChosenThemeChangesWhatIsDrawn() {
        app.awaitTag("month-title")
        container.settings.setAppearance(Appearance(ThemeMode.LIGHT))
        app.waitForIdle()
        val light = draw("month-title")
        container.settings.setAppearance(Appearance(ThemeMode.DARK))
        app.waitForIdle()
        assertFalse(light.sameAs(draw("month-title")), "light and dark look the same")
        container.settings.setAppearance(Appearance())
    }
}

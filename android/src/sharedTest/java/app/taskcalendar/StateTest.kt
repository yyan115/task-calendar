package app.taskcalendar

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Palette
import app.taskcalendar.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.assertTrue

/** Going back, rotating and recreating the screen keep the place and what was typed. */
@RunWith(AndroidJUnit4::class)
class StateTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    private fun recreate() {
        app.activityRule.scenario.recreate()
        app.waitForIdle()
    }

    private fun showsMonth(month: YearMonth) {
        // A new activity draws its screens a moment after it is created.
        app.awaitTag("month-title")
        app.assertTitle(month)
    }

    @Test
    fun theMonthSurvivesOpeningAnEntryAndComingBack() {
        val later = YearMonth.from(today).plusMonths(2)
        val middle = 15
        val day = later.atDay(middle)
        runBlocking { container.repository.create(draft("Far away", date = day, repeat = null)) }
        app.clickDescription("Next month")
        app.waitForIdle()
        app.clickDescription("Next month")
        app.waitForIdle()
        showsMonth(later)

        app.openDay(day)
        app.clickTag("row-Far away")
        app.awaitTag("detail")
        app.back()
        app.awaitTag("day-list")
        app.back()
        showsMonth(later)

        app.openTab("SCHEDULE")
        app.openTab("CALENDAR")
        showsMonth(later)

        recreate()
        showsMonth(later)
    }

    @Test
    fun aBrowsedMonthWithoutASelectedDaySurvives() {
        val earlier = YearMonth.from(today).minusMonths(1)
        app.clickDescription("Previous month")
        app.waitForIdle()
        showsMonth(earlier)
        app.openTab("SETTINGS")
        app.openTab("CALENDAR")
        showsMonth(earlier)
        app.clickDescription("Add")
        app.awaitTag("title")
        app.back()
        showsMonth(earlier)
    }

    @Test
    fun theScheduleScrollPositionSurvives() {
        val events = 40
        val last = "row-Event ${events - 1}"
        createDailyEvents(events)
        app.openTab("SCHEDULE")
        app.awaitTag("schedule-list")
        app.onNodeWithTag("schedule-list").performScrollToNode(hasTestTag(last))
        app.clickTag(last)
        app.awaitTag("detail")
        app.back()
        app.onNodeWithTag(last).assertIsDisplayed()
        app.openTab("CALENDAR")
        app.openTab("SCHEDULE")
        app.onNodeWithTag(last).assertIsDisplayed()
        recreate()
        app.awaitTag("schedule-list")
        app.onNodeWithTag(last).assertIsDisplayed()
    }

    @Test
    fun theHistoryScrollPositionSurvivesRecreation() {
        val weeks = 40L
        recordWeekly("Long history", weeks)
        val oldest = "history-${today.minusWeeks(weeks)}"
        app.openTab("SCHEDULE")
        app.clickTag("row-Long history")
        app.awaitTag("detail")
        app.onNodeWithTag("detail").performScrollToNode(hasTestTag(oldest))
        recreate()
        app.awaitTag("detail")
        app.onNodeWithTag(oldest).assertIsDisplayed()
    }

    @Test
    fun typedFormFieldsSurviveRecreation() {
        app.clickDescription("Add")
        // Chosen first: typing further down scrolls the type buttons out of view.
        app.awaitTag("title")
        app.click("Event")
        app.onNodeWithTag("title").performTextInput("Typed title")
        app.onNodeWithTag("notes").performTextInput("Typed notes")
        recreate()
        app.awaitTag("title")
        app.onNodeWithTag("title").assertTextContains("Typed title")
        app.onNodeWithTag("notes").assertTextContains("Typed notes")
        // The type stays chosen, and the bar that names it stays on screen above the keyboard.
        app.awaitText("New event")
        val title = app.onNodeWithText("New event").fetchSemanticsNode()
        val screen = app.onNodeWithTag("title").fetchSemanticsNode()
        assertTrue(
            title.boundsInRoot.height > 0 && title.positionInRoot.y >= 0,
            "title at ${title.positionInRoot} size ${title.size}, visible ${title.boundsInRoot}, " +
                "field at ${screen.positionInRoot}",
        )
    }

    @Test
    fun aTypedRemarkSurvivesRecreation() {
        runBlocking { container.repository.create(draft("Water plants")) }
        app.openTab("SCHEDULE")
        app.clickDescription("More options")
        app.click("Complete with remark")
        app.onNodeWithTag("remark").performTextInput("Half typed")
        recreate()
        app.awaitTag("remark")
        app.onNodeWithTag("remark").assertTextContains("Half typed")
    }

    @Test
    fun theChosenAppearanceIsKept() {
        try {
            app.openTab("SETTINGS")
            app.clickTag("settings-appearance")
            app.clickTag("palette-forest")
            app.clickTag("pure-black")
            val _ =
                waitFor("the choice") {
                    container.settings.appearance.value
                        .takeIf { it.palette == Palette.FOREST && it.pureBlack }
                }
            recreate()
            app.awaitTag("palette-forest")
            assertEquals(
                Appearance(ThemeMode.SYSTEM, Palette.FOREST, true),
                container.settings.appearance.value,
            )
        } finally {
            container.settings.setAppearance(Appearance())
        }
    }

    private fun createDailyEvents(count: Int) {
        runBlocking {
            repeat(count) {
                val date = today.plusDays(it.toLong())
                val _ =
                    container.repository
                        .create(draft("Event $it", EntryType.EVENT, date = date, repeat = null))
            }
        }
    }

    /** A weekly task that was done in each of the past [weeks]. */
    private fun recordWeekly(
        title: String,
        weeks: Long,
    ) {
        runBlocking {
            val id = container.repository.create(draft(title, date = today.minusWeeks(weeks)))
            for (week in weeks downTo 1) {
                val date = today.minusWeeks(week)
                val _ = container.repository.record(id, date, Action.DONE, date, "")
            }
        }
    }
}

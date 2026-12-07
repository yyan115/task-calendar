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
import app.taskcalendar.ui.monthHeading
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.junit.Test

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
        app.onNodeWithTag("month-title").assertTextContains(monthHeading(month))
    }

    @Test
    fun theMonthSurvivesOpeningAnEntryAndComingBack() {
        val later = YearMonth.from(today).plusMonths(2)
        val day = later.atDay(15)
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
        runBlocking {
            repeat(40) {
                container.repository.create(
                    draft("Event $it", EntryType.EVENT, date = today.plusDays(it.toLong()), repeat = null),
                )
            }
        }
        app.openTab("SCHEDULE")
        app.awaitTag("schedule-list")
        app.onNodeWithTag("schedule-list").performScrollToNode(hasTestTag("row-Event 39"))
        app.clickTag("row-Event 39")
        app.awaitTag("detail")
        app.back()
        app.onNodeWithTag("row-Event 39").assertIsDisplayed()
        app.openTab("CALENDAR")
        app.openTab("SCHEDULE")
        app.onNodeWithTag("row-Event 39").assertIsDisplayed()
        recreate()
        app.awaitTag("schedule-list")
        app.onNodeWithTag("row-Event 39").assertIsDisplayed()
    }

    @Test
    fun theHistoryScrollPositionSurvivesRecreation() {
        val weeks = 40L
        runBlocking {
            val id = container.repository.create(draft("Long history", date = today.minusWeeks(weeks)))
            for (week in weeks downTo 1) {
                val date = today.minusWeeks(week)
                container.repository.record(id, date, Action.DONE, date, "")
            }
        }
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
            "title at ${title.positionInRoot} size ${title.size}, visible ${title.boundsInRoot}, " +
                "field at ${screen.positionInRoot}",
            title.boundsInRoot.height > 0 && title.positionInRoot.y >= 0,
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
            waitFor("the choice") { container.settings.appearance.value.takeIf { it.palette == Palette.FOREST && it.pureBlack } }
            recreate()
            app.awaitTag("palette-forest")
            assertEquals(Appearance(ThemeMode.SYSTEM, Palette.FOREST, true), container.settings.appearance.value)
        } finally {
            container.settings.setAppearance(Appearance())
        }
    }

    @Test
    fun typedServerAddressSurvivesTabsAndRecreation() {
        app.openTab("SETTINGS")
        app.clickTag("settings-server")
        app.onNodeWithTag("address").performTextInput("https://calendar.example.org")
        app.openTab("SCHEDULE")
        app.openTab("SETTINGS")
        app.onNodeWithTag("address").assertTextContains("https://calendar.example.org")
        recreate()
        app.awaitTag("address")
        app.onNodeWithTag("address").assertTextContains("https://calendar.example.org")
    }
}

package app.taskcalendar

import android.content.res.Configuration
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Palette
import app.taskcalendar.data.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertTrue
import android.provider.Settings as AndroidSettings

/** What the layout matrix asks the system for, and how Android stores the navigation type. */
private const val GESTURE_NAVIGATION = 2
private const val BUTTON_NAVIGATION = 0
private const val SCALE_ROUNDING = 0.01f

/** Draws every screen and dialog, full and empty, and applies [ScreenRules] to each. */
@RunWith(AndroidJUnit4::class)
class ScreenRulesTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val rotation = InstrumentationRegistry.getArguments().getString("rotation")
    private val palette = InstrumentationRegistry.getArguments().getString("palette")
    private val today = LocalDate.now()

    @Before
    fun rotate() {
        if (rotation == null) return
        if (rotation == "1") device.setOrientationLeft() else device.setOrientationNatural()
        device.waitForIdle()
        app.waitForIdle()
    }

    @After
    fun releaseRotation() {
        if (rotation != null) device.unfreezeRotation()
    }

    /** The palette of the run, as the runs of the theme check choose it. */
    @Before
    fun choosePalette() {
        if (palette == null) return
        val black = InstrumentationRegistry.getArguments().getString("black") == "true"
        container.settings
            .setAppearance(Appearance(ThemeMode.SYSTEM, Palette.fromCode(palette), black))
        app.waitForIdle()
    }

    @After
    fun restoreAppearance() {
        if (palette != null) container.settings.setAppearance(Appearance())
    }

    /** The layout matrix says what it set up. This fails when a setting did not take effect. */
    @Test
    fun theConfigurationIsApplied() {
        val arguments = InstrumentationRegistry.getArguments()
        val fontScale = arguments.getString("fontScale")?.toFloat() ?: return
        val configuration = context.resources.configuration
        assertEquals("font scale", fontScale, configuration.fontScale, SCALE_ROUNDING)
        val night =
            configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
        assertEquals("dark theme", arguments.getString("night") == "yes", night)
        val mode = AndroidSettings.Secure.getInt(context.contentResolver, "navigation_mode")
        assertEquals("navigation type", navigationMode(arguments.getString("nav")), mode)
        app.activityRule.scenario.onActivity { activity ->
            val window = activity.windowManager.currentWindowMetrics.bounds
            assertEquals(
                "window size",
                listOf("width", "height").joinToString("x") { arguments.getString(it).orEmpty() },
                "${window.width()}x${window.height()}",
            )
        }
    }

    private fun navigationMode(name: String?): Int = if (name == "gestural") GESTURE_NAVIGATION else BUTTON_NAVIGATION

    @Test
    fun everyScreenWithData() {
        val rules = ScreenRules(app)
        seedScreens(today)
        // The month is drawn before the database reports the new entries.
        app.await(hasContentDescription("Water plants", substring = true))
        calendarScreens(rules)
        taskScreens(rules)
        eventScreens(rules)
        settingsScreens(rules)
        assertTrue(rules.violations.isEmpty(), rules.violations.joinToString("\n"))
    }

    private fun calendarScreens(rules: ScreenRules) {
        rules.check("calendar")
        app.clickTag("month-title")
        app.awaitTag("month-picker")
        rules.check("month-picker")
        app.clickTag("go-to-date")
        app.awaitText("OK")
        rules.check("go-to-date")
        app.click("Cancel")
        app.awaitTag("month-picker")
        app.click("Cancel")

        app.clickTag("view-menu")
        app.awaitTag("view-week")
        rules.check("view-menu")
        app.clickTag("view-week")
        app.awaitTag("week-view")
        rules.check("week")
        app.onAllNodesWithTag("block")[0].performScrollTo()
        rules.check("week-blocks")
        app.openView("day")
        rules.check("day")
        app.onAllNodesWithTag("block")[0].performScrollTo()
        rules.check("day-blocks")
        app.openView("month")
        app.await(hasContentDescription("Water plants", substring = true))

        app.openDay(today)
        rules.check("day-sheet")
        app.closeDay()
    }

    private fun openFromSchedule(title: String) {
        app.openTab("SCHEDULE")
        app.awaitTag("schedule-list")
        app.onNodeWithTag("schedule-list").performScrollToNode(hasTestTag("row-$title"))
        app.clickTag("row-$title")
        app.awaitTag("detail")
    }

    private fun discardEdits() {
        // The close button: a back press may only close the keyboard.
        app.clickDescription("Cancel")
        app.awaitText("Unsaved changes")
    }

    private fun taskScreens(rules: ScreenRules) {
        app.openTab("SCHEDULE")
        app.awaitTag("schedule-list")
        rules.check("schedule")
        openFromSchedule("Water plants")
        rules.check("task-page")
        val skipped = "history-${today.minusWeeks(1)}"
        app.onNodeWithTag("detail").performScrollToNode(hasTestTag(skipped))
        rules.check("task-history")
        app.clickTag(skipped)
        app.awaitTag("remark")
        rules.check("result-dialog")
        app.openKeyboard(app.onNodeWithTag("remark").performScrollTo())
        rules.checkAboveKeyboard("result-dialog", "Save", "Cancel")
        app.click("Cancel")

        app.clickDescription("Delete")
        app.awaitText("Delete task")
        rules.check("delete-dialog")
        app.click("Cancel")

        app.clickDescription("Edit")
        app.awaitTag("editor")
        rules.check("editor-task")
        app.onNodeWithTag("repeat").performScrollTo().performClick()
        app.onNodeWithText("Custom").performScrollTo().performClick()
        rules.check("repeat-dialog")
        app.openKeyboard(app.onNodeWithTag("interval").performScrollTo())
        rules.checkAboveKeyboard("repeat-dialog", "OK", "Cancel")
        app.click("Cancel")
        app.onNodeWithTag("title").performScrollTo().performTextInput("Changed ")
        discardEdits()
        rules.check("discard-dialog")
        app.click("Discard")
        app.awaitTag("detail")
        app.clickDescription("Back")
    }

    private fun eventScreens(rules: ScreenRules) {
        openFromSchedule("Library visit with a rather long title")
        rules.check("event-page")
        app.clickDescription("Edit")
        app.awaitTag("editor")
        rules.check("editor-event")
        app.onNodeWithText("Date").performScrollTo().performClick()
        rules.check("date-picker")
        // Small screens type the date.
        val typed = hasSetTextAction() and hasAnyAncestor(isDialog())
        val dateField = app.onAllNodes(typed)
        if (dateField.fetchSemanticsNodes().isNotEmpty()) {
            app.openKeyboard(dateField[0])
            rules.checkAboveKeyboard("date-picker", "OK", "Cancel")
        }
        app.click("Cancel")
        app.onNodeWithText("Start time").performScrollTo().performClick()
        rules.check("time-picker")
        app.openKeyboard(app.onAllNodes(typed)[0])
        rules.checkAboveKeyboard("time-picker", "OK", "Cancel")
        app.click("Cancel")
        app.onNodeWithTag("notes").performScrollTo()
        rules.check("editor-bottom")
        app.clickDescription("Cancel")
        app.awaitTag("detail")
        app.clickDescription("Back")
    }

    private fun settingsScreens(rules: ScreenRules) {
        app.openTab("SETTINGS")
        app.awaitTag("settings")
        rules.check("settings")
        val server = listOfNotNull("server".takeIf { container.server.page != null })
        val pages =
            listOf("appearance", "date_time", "permissions") + server + listOf("data", "about")
        for (page in pages) {
            // With large text the lower rows are off screen.
            app.onNodeWithTag("settings-$page").performScrollTo()
            app.clickTag("settings-$page")
            app.settle()
            rules.check("settings-$page")
            if (page == "about") licenses(rules)
            app.back()
            app.awaitTag("settings-$page")
        }
    }

    private fun licenses(rules: ScreenRules) {
        app.onNodeWithTag("licenses").performScrollTo()
        app.clickTag("licenses")
        app.settle()
        rules.check("settings-licenses")
        app.back()
        app.awaitTag("licenses")
    }

    @Test
    fun everyScreenWithoutData() {
        val rules = ScreenRules(app)
        app.awaitTag("month-title")
        rules.check("empty-calendar")
        app.clickTag("view-menu")
        app.clickTag("view-week")
        app.awaitTag("week-view")
        rules.check("empty-week")
        app.clickTag("view-menu")
        app.clickTag("view-day")
        app.awaitTag("day-view")
        rules.check("empty-day-view")
        app.clickTag("view-menu")
        app.clickTag("view-month")
        app.awaitTag("month-title")
        app.openDay(today)
        rules.check("empty-day")
        app.closeDay()
        app.openTab("SCHEDULE")
        app.awaitText("Nothing scheduled")
        rules.check("empty-schedule")
        app.clickDescription("Add")
        app.awaitTag("editor")
        rules.check("new-task")
        app.back()
        assertTrue(rules.violations.isEmpty(), rules.violations.joinToString("\n"))
    }
}

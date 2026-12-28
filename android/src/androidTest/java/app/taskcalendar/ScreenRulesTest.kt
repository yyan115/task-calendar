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
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Palette
import app.taskcalendar.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import android.provider.Settings as AndroidSettings

private const val LONG =
    "Annual check of the smoke alarms, the fire extinguisher and the first aid box"

/** Draws every screen and dialog, full and empty, and applies [ScreenRules] to each. */
@RunWith(AndroidJUnit4::class)
class ScreenRulesTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val rotation = InstrumentationRegistry.getArguments().getString("rotation")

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

    private val palette = InstrumentationRegistry.getArguments().getString("palette")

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

    private val today = LocalDate.now()

    private fun seed() =
        runBlocking {
            val repository = container.repository
            val history = repository.create(draft("Water plants", date = today.minusWeeks(2)))
            val _ =
                repository
                    .record(history, today.minusWeeks(2), Action.DONE, today.minusWeeks(2), "")
            val _ =
                repository.record(
                    history,
                    today.minusWeeks(1),
                    Action.SKIPPED,
                    today.minusDays(6),
                    "Away for the whole week, so a neighbour looked after the plants on the balcony instead",
                )
            val _ =
                repository.create(
                    draft(
                        "Replace air filter",
                        date = today.minusDays(3),
                        repeat = Repeat(RepeatUnit.MONTH, 3),
                    ),
                )
            val _ =
                repository.create(draft(LONG, date = today, repeat = Repeat(RepeatUnit.YEAR, 1)))
            val _ = repository.create(draft("Take out recycling"))
            val _ =
                repository.create(
                    draft("Library visit with a rather long title", EntryType.EVENT, today, null)
                        .copy(
                            startTime = LocalTime.of(14, 30),
                            endTime = LocalTime.of(15, 30),
                            alertTime = LocalTime.of(14, 0),
                            notes = "Return the two books and ask about the reservation. " + LONG,
                        ),
                )
            val _ =
                repository.create(
                    draft("Dentist appointment", EntryType.EVENT, today, null).copy(
                        startTime = LocalTime.of(15, 0),
                        endTime = LocalTime.of(16, 0),
                    ),
                )
            val _ =
                repository.create(
                    draft("Call the bank", EntryType.EVENT, today, null)
                        .copy(startTime = LocalTime.of(9, 0)),
                )
            for (title in listOf("🎂 Birthday", "عيد ميلاد", "Bins", "Rent", "Bank")) {
                val _ = repository.create(draft(title, EntryType.EVENT, today.plusDays(2), null))
            }
            repository.create(draft("Passport renewal", date = today.plusMonths(14), repeat = null))
        }

    /** The layout matrix says what it set up. This fails when a setting did not take effect. */
    @Test
    fun theConfigurationIsApplied() {
        val arguments = InstrumentationRegistry.getArguments()
        val fontScale = arguments.getString("fontScale")?.toFloat() ?: return
        val configuration = context.resources.configuration
        assertEquals("font scale", fontScale, configuration.fontScale, 0.01f)
        val night =
            configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
        assertEquals("dark theme", arguments.getString("night") == "yes", night)
        val mode = AndroidSettings.Secure.getInt(context.contentResolver, "navigation_mode")
        assertEquals(
            "navigation type",
            if (arguments.getString("nav") == "gestural") 2 else 0,
            mode,
        )
        app.activityRule.scenario.onActivity { activity ->
            val window = activity.windowManager.currentWindowMetrics.bounds
            assertEquals(
                "window size",
                "${arguments.getString("width")}x${arguments.getString("height")}",
                "${window.width()}x${window.height()}",
            )
        }
    }

    @Test
    fun everyScreenWithData() {
        val rules = ScreenRules(app)
        val _ = seed()
        // The month is drawn before the database reports the new entries.
        app.await(hasContentDescription("Water plants", substring = true))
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
        app.clickTag("view-menu")
        app.clickTag("view-day")
        app.awaitTag("day-view")
        rules.check("day")
        app.onAllNodesWithTag("block")[0].performScrollTo()
        rules.check("day-blocks")
        app.clickTag("view-menu")
        app.clickTag("view-month")
        app.awaitTag("month-title")
        app.await(hasContentDescription("Water plants", substring = true))

        app.openDay(today)
        rules.check("day-sheet")
        app.closeDay()

        app.openTab("SCHEDULE")
        app.awaitTag("schedule-list")
        rules.check("schedule")

        app.onNodeWithTag("schedule-list").performScrollToNode(hasTestTag("row-Water plants"))
        app.clickTag("row-Water plants")
        app.awaitTag("detail")
        rules.check("task-page")
        app
            .onNodeWithTag("detail")
            .performScrollToNode(hasTestTag("history-${today.minusWeeks(1)}"))
        rules.check("task-history")
        app.clickTag("history-${today.minusWeeks(1)}")
        app.awaitTag("remark")
        rules.check("result-dialog")
        // A dialog that has just opened may not take a tap yet, and then no keyboard comes.
        app.settle()
        app.onNodeWithTag("remark").performScrollTo().performClick()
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
        app.settle()
        app.onNodeWithTag("interval").performScrollTo().performClick()
        rules.checkAboveKeyboard("repeat-dialog", "OK", "Cancel")
        app.click("Cancel")
        app.onNodeWithTag("title").performScrollTo().performTextInput("Changed ")
        // The close button: a back press may only close the keyboard.
        app.clickDescription("Cancel")
        app.awaitText("Unsaved changes")
        rules.check("discard-dialog")
        app.click("Discard")
        app.awaitTag("detail")
        app.clickDescription("Back")

        app.openTab("SCHEDULE")
        app
            .onNodeWithTag("schedule-list")
            .performScrollToNode(hasTestTag("row-Library visit with a rather long title"))
        app.clickTag("row-Library visit with a rather long title")
        app.awaitTag("detail")
        rules.check("event-page")
        app.clickDescription("Edit")
        app.awaitTag("editor")
        rules.check("editor-event")
        app.onNodeWithText("Date").performScrollTo().performClick()
        rules.check("date-picker")
        // Small screens type the date.
        val dateField = app.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        if (dateField.fetchSemanticsNodes().isNotEmpty()) {
            app.settle()
            dateField[0].performClick()
            rules.checkAboveKeyboard("date-picker", "OK", "Cancel")
        }
        app.click("Cancel")
        app.onNodeWithText("Start time").performScrollTo().performClick()
        rules.check("time-picker")
        app.settle()
        app.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[0].performClick()
        rules.checkAboveKeyboard("time-picker", "OK", "Cancel")
        app.click("Cancel")
        app.onNodeWithTag("notes").performScrollTo()
        rules.check("editor-bottom")
        app.clickDescription("Cancel")
        app.awaitTag("detail")
        app.clickDescription("Back")

        app.openTab("SETTINGS")
        app.awaitTag("settings")
        rules.check("settings")
        val server = listOfNotNull("server".takeIf { container.server.page != null })
        for (page in listOf("appearance", "date_time", "permissions") + server +
            listOf("data", "about")) {
            // With large text the lower rows are off screen.
            app.onNodeWithTag("settings-$page").performScrollTo()
            app.clickTag("settings-$page")
            app.settle()
            rules.check("settings-$page")
            if (page == "about") {
                app.onNodeWithTag("licenses").performScrollTo()
                app.clickTag("licenses")
                app.settle()
                rules.check("settings-licenses")
                app.back()
                app.awaitTag("licenses")
            }
            app.back()
            app.awaitTag("settings-$page")
        }
        assertTrue(rules.violations.joinToString("\n"), rules.violations.isEmpty())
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
        assertTrue(rules.violations.joinToString("\n"), rules.violations.isEmpty())
    }
}

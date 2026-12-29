package app.taskcalendar

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.data.Formats
import app.taskcalendar.data.TimeFormat
import app.taskcalendar.ui.shortDate
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val SEVERAL_DAYS = 3
private const val MORE_DAYS = 4

/** Far enough for any date that the tests look at. */
private const val MOST_TURNS = 2

/** The editor with every field, and the rows of each kind. */
@RunWith(AndroidJUnit4::class)
class EditorCasesTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    private fun create(
        title: String,
        repeat: Repeat? = weekly,
        date: LocalDate = today,
    ): String =
        runBlocking { container.repository.create(draft(title, date = date, repeat = repeat)) }

    private fun edit(title: String) {
        app.openTab("SCHEDULE")
        app.clickTag("row-$title")
        app.clickDescription("Edit")
        app.awaitTag("editor")
    }

    private fun tapShown(text: String) {
        app.awaitText(text)
        app.onNodeWithText(text).performScrollTo()
        app.click(text)
    }

    private fun entry() = data().entries.single()

    /** Turns the month until the day is in its grid. */
    private fun pageTo(date: LocalDate) {
        app.awaitTag("month-title")
        repeat(MOST_TURNS) {
            val shown = app.onAllNodesWithTag("day-$date").fetchSemanticsNodes()
            if (shown.isEmpty()) app.clickDescription("Next month")
        }
    }

    @Test
    fun aCustomRepeatIsKeptAndCanBeTurnedOff() {
        val _ = create("Filter", Repeat(RepeatUnit.DAY, SEVERAL_DAYS))
        edit("Filter")
        app.clickTag("repeat")
        app.awaitTag("interval")
        app.onNodeWithTag("interval").performTextReplacement("0")
        app.onNodeWithText("OK").assertIsNotEnabled()
        app.onNodeWithTag("interval").performTextReplacement("$MORE_DAYS")
        app.click("OK")
        app.click("Save")
        app.until { entry().repeat == Repeat(RepeatUnit.DAY, MORE_DAYS) }
        app.clickDescription("Edit")
        app.clickTag("repeat")
        app.click("Never")
        app.click("OK")
        app.click("Save")
        app.until { entry().repeat == null }
        assertNull(entry().repeat)
    }

    @Test
    fun anEndTimeAndAReminderTimeCanBeSetAndRemoved() {
        runBlocking {
            val _ = container.repository.create(draft("Call", EntryType.EVENT, today, null))
        }
        edit("Call")
        app.onNodeWithTag("switch-all-day").performScrollTo()
        app.clickTag("switch-all-day")
        tapShown("End time")
        app.click("OK")
        tapShown("Clear end time")
        app.onAllNodesWithText("Clear end time").assertCountEquals(0)
        app.onNodeWithTag("switch-notify").performScrollTo()
        app.clickTag("switch-notify")
        tapShown("Reminder time")
        app.click("OK")
        app.click("Save")
        app.until { entry().startTime != null }
        assertNull(entry().endTime)
    }

    @Test
    fun aFormWithoutATitleSaysWhatIsMissing() {
        app.openTab("SCHEDULE")
        app.clickDescription("Add")
        app.awaitTag("title")
        app.click("Save")
        app.awaitText(context.getString(R.string.error_title_required))
        app.onAllNodesWithTag("editor").assertCountEquals(1)
    }

    @Test
    fun anEditorOfAnEntryDeletedElsewhereCloses() {
        val id = create("Gone")
        edit("Gone")
        runBlocking { val _ = container.repository.delete(id) }
        app.until { app.onAllNodesWithTag("editor").fetchSemanticsNodes().isEmpty() }
        app.onAllNodesWithTag("editor").assertCountEquals(0)
    }

    @Test
    fun aWeeklyRepeatIsShownAsChosen() {
        val _ = create("Water plants")
        edit("Water plants")
        app.clickTag("repeat")
        app.awaitText("Custom")
        app.click("Cancel")
        app.awaitText("Every week")
        assertEquals(weekly, entry().repeat)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun aTimeIsShownForTypingOnA24HourClock() {
        container.settings.setFormats(Formats(time = TimeFormat.H24))
        runBlocking {
            val _ = container.repository.create(draft("Call", EntryType.EVENT, today, null))
        }
        edit("Call")
        app.onNodeWithTag("switch-all-day").performScrollTo()
        app.clickTag("switch-all-day")
        tapShown("Start time")
        app.click("OK")
        app.click("Save")
        app.until { entry().startTime != null }
        assertEquals(EntryType.EVENT, entry().type)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun aDateThatIsNotTypedInFullLeavesTheDateAsItWas() {
        val _ = create("Water plants")
        edit("Water plants")
        app.onNodeWithText("Next due date").performScrollTo()
        app.click("Next due date")
        app.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("1")
        app.click("OK")
        app.click("Save")
        app.until { app.onAllNodesWithTag("editor").fetchSemanticsNodes().isEmpty() }
        assertEquals(today, entry().date)
    }

    @Test
    fun aRecordIsDatedWithAChosenDay() {
        val _ = create("Water plants")
        app.openDay(today)
        app.clickDescription("More options")
        app.click("Complete with remark")
        app.click("Date")
        app.click("OK")
        app.click("Date")
        // The dialog of the date lies over that of the result, and each has its own Cancel.
        app.onAllNodesWithText("Cancel").onLast().performClick()
        app.click("Save")
        app.until { data().records.singleOrNull()?.actedDate == today }
        assertEquals(today, data().records.single().actedDate)
    }

    @Test
    fun undoingWithoutARecordChangesNothing() {
        val id = create("Water plants")
        val undone = runBlocking { container.repository.undo(id, today) }
        assertEquals(false, undone)
    }

    @Test
    fun anOverdueTaskSaysSinceWhenOnItsPage() {
        val _ = create("Late task", date = today.minusDays(1))
        app.openTab("SCHEDULE")
        app.clickTag("row-Late task")
        app.awaitTag("detail")
        app.awaitText("Overdue since ${shortDate(today.minusDays(1))}")
    }

    @Test
    fun theSettingsPageOfPermissionsListsThem() {
        app.openTab("SETTINGS")
        app.clickTag("settings-permissions")
        app.awaitTag("permission-notifications")
        app.awaitTag("permission-battery")
    }

    @Test
    fun theScheduleShowsEveryKindOfRow() {
        val done = create("Done task", date = today)
        val skipped = create("Skipped task", date = today)
        val _ = create("Late task", date = today.minusDays(1))
        runBlocking {
            val _ = container.repository.record(done, today, Action.DONE, today, "Used the can")
            val _ = container.repository.record(skipped, today, Action.SKIPPED, today, "")
        }
        app.openDay(today)
        app.awaitText("Used the can")
        app.await(hasText("Skipped", substring = true))
        app.clickDescription("Edit the record of Skipped task")
        app.click("Cancel")
        app.back()
        pageTo(today.plusWeeks(1))
        app.openDay(today.plusWeeks(1))
        app.awaitTag("row-Done task")
        app.back()
        // Beyond the next date of a task, its later dates are only planned.
        pageTo(today.plusWeeks(2))
        app.openDay(today.plusWeeks(2))
        app.awaitTag("row-Done task")
        assertEquals(2, data().records.size)
    }

    @Test
    fun aRecordsDateAndALineBetweenRecordsAreShown() {
        val id = create("Water plants", date = today.minusWeeks(2))
        runBlocking {
            val _ =
                container.repository
                    .record(id, today.minusWeeks(2), Action.DONE, today.minusWeeks(2), "")
            val _ =
                container.repository
                    .record(id, today.minusWeeks(1), Action.DONE, today.minusWeeks(1), "")
        }
        app.openTab("SCHEDULE")
        app.clickTag("row-Water plants")
        app.awaitTag("history-${today.minusWeeks(1)}")
        app.awaitTag("history-${today.minusWeeks(2)}")
        app.clickTag("history-${today.minusWeeks(1)}")
        app.click("Cancel")
        assertEquals(2, data().records.size)
    }
}

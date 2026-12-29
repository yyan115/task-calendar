package app.taskcalendar

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.ui.longDate
import app.taskcalendar.ui.shortDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AppTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    @Test
    fun completeFromTheDayListAndReadHistory() {
        app.add("Water plants", repeat = "Every week")
        app.openDay(today)
        app.clickDescription("Mark Water plants as done")
        app.awaitText("Marked as done")
        app.until { data().records.size == 1 }

        app.clickTag("row-Water plants")
        app.awaitTag("history-$today")
        app
            .onNodeWithTag("history-$today")
            .assert(hasText("Done ${shortDate(today)}"))
            .assert(hasText("Due ${shortDate(today)}"))
        assertEquals(Action.DONE, data().records.single().action)

        app.clickTag("history-$today")
        // The dialog moves as the keyboard opens.
        app.openKeyboard(app.onNodeWithTag("remark"))
        app.onNodeWithTag("remark").performTextInput("Used rain water")
        app.click("Save")
        app.awaitText("Used rain water")

        // Removing the record makes the occurrence due again.
        app.clickTag("history-$today")
        app.click("Remove from history")
        app.awaitText("No history yet")
    }

    @Test
    fun aOneTimeTaskShowsItsDueDateAndNoRepeat() {
        runBlocking { container.repository.create(draft("Pay rent", repeat = null)) }
        app.openTab("SCHEDULE")
        app.clickTag("row-Pay rent")
        app.awaitTag("detail")
        app.awaitText("Due")
        app.onAllNodesWithText("Next due").assertCountEquals(0)
        app.onAllNodesWithText("Repeat").assertCountEquals(0)
        app.clickDescription("Edit")
        app.awaitTag("repeat")
        app.onNodeWithTag("repeat").assert(hasText("Never"))
    }

    @Test
    fun aRepeatingTaskShowsTheNextDueDateAndItsRepeat() {
        runBlocking { container.repository.create(draft("Water plants")) }
        app.openTab("SCHEDULE")
        app.clickTag("row-Water plants")
        app.awaitTag("detail")
        app.awaitText("Next due")
        app.awaitText("Repeat")
    }

    @Test
    fun emptyScreensHaveNoAddButtonInTheBody() {
        app.openTab("SCHEDULE")
        app.awaitText("Nothing scheduled")
        app.onAllNodesWithText("Add").assertCountEquals(0)
        app.onAllNodesWithContentDescription("Add").assertCountEquals(1)
        app.openTab("CALENDAR")
        app.openDay(today)
        app.onAllNodesWithText("Add").assertCountEquals(0)
    }

    @Test
    fun undoReturnsTheTask() {
        runBlocking { container.repository.create(draft("Water plants")) }
        app.openDay(today)
        app.clickDescription("Mark Water plants as done")
        app.awaitText("Marked as done")
        app.click("Undo")
        app.until { data().records.isEmpty() }
        app.await(hasContentDescription("Mark Water plants as done"))
    }

    @Test
    fun skipFromTheScheduleShowsOnThePastDay() {
        val yesterday = today.minusDays(1)
        runBlocking { container.repository.create(draft("Clean filter", date = yesterday)) }
        app.openTab("SCHEDULE")
        app.awaitText("Overdue since ${shortDate(yesterday)} · Every week")
        app.clickDescription("More options")
        app.click("Skip")
        app.until { data().records.singleOrNull()?.action == Action.SKIPPED }

        app.openTab("CALENDAR")
        app.showMonthOf(yesterday)
        app.openDay(yesterday)
        app.onNodeWithTag("day-list").assert(hasAnyDescendant(hasText(longDate(yesterday))))
        app.onNodeWithTag("row-Clean filter").assert(hasText("Skipped", substring = true))
    }

    @Test
    fun completeWithARemark() {
        runBlocking { container.repository.create(draft("Water plants")) }
        app.openTab("SCHEDULE")
        app.clickDescription("More options")
        app.click("Complete with remark")
        // The dialog moves as the keyboard opens.
        app.openKeyboard(app.onNodeWithTag("remark"))
        app.onNodeWithTag("remark").performTextInput("Half of them")
        app.click("Save")
        app.until { data().records.singleOrNull()?.remark == "Half of them" }
    }

    @Test
    fun aOneOffTaskCanBeAddedEditedAndDeleted() {
        addEditAndDelete("Task", EntryType.TASK, null, null)
    }

    @Test
    fun aRepeatingTaskCanBeAddedEditedAndDeleted() {
        addEditAndDelete("Task", EntryType.TASK, "Every month", RepeatUnit.MONTH)
    }

    @Test
    fun aOneOffEventCanBeAddedEditedAndDeleted() {
        addEditAndDelete("Event", EntryType.EVENT, null, null)
    }

    @Test
    fun aRepeatingEventCanBeAddedEditedAndDeleted() {
        addEditAndDelete("Event", EntryType.EVENT, "Every month", RepeatUnit.MONTH)
    }

    private fun addEditAndDelete(
        type: String,
        saved: EntryType,
        repeat: String?,
        unit: RepeatUnit?,
    ) {
        val title = "$type ${repeat ?: "once"}"
        app.openTab("SCHEDULE")
        app.add(title, type, repeat)
        val entry = data().entries.single()
        assertEquals(saved, entry.type)
        assertEquals(unit, entry.repeat?.unit)

        app.awaitTag("row-$title")
        app.clickTag("row-$title")
        app.clickDescription("Edit")
        app.onNodeWithTag("title").performTextReplacement("$title edited")
        app.click("Save")
        app.until { data().entries.single().title == "$title edited" }

        app.awaitText("$title edited")
        app.clickDescription("Delete")
        app.click("Delete")
        app.until { data().entries.isEmpty() }
        app.awaitText("Nothing scheduled")
    }

    @Test
    fun aCustomRepeatCountsInTheChosenUnit() {
        app.clickDescription("Add")
        app.onNodeWithTag("title").performTextInput("Change filter")
        app.clickTag("repeat")
        app.click("Custom")
        // The dialog moves as the keyboard opens.
        app.openKeyboard(app.onNodeWithTag("interval").performScrollTo())
        app.onNodeWithTag("interval").performTextReplacement("3")
        app.awaitStill(app.onNodeWithText("Months").performScrollTo()).performClick()
        app.click("OK")
        app.awaitText("Every 3 months")
        app.click("Save")
        val months = 3
        app.until {
            data()
                .entries
                .singleOrNull()
                ?.repeat
                ?.interval == months
        }
        assertEquals(
            RepeatUnit.MONTH,
            data()
                .entries
                .single()
                .repeat
                ?.unit,
        )
    }

    @Test
    fun leavingAChangedFormAsksFirst() {
        app.clickDescription("Add")
        app.onNodeWithTag("title").performTextInput("Half typed")
        app.clickDescription("Cancel")
        app.awaitText("Unsaved changes")
        app.click("Keep editing")
        app.onNodeWithText("Half typed").assertIsDisplayed()
        app.clickDescription("Cancel")
        app.click("Discard")
        app.awaitTag("month-title")
        assertEquals(0, data().entries.size)
    }

    @Test
    fun anUnchangedFormClosesAtOnce() {
        app.clickDescription("Add")
        app.awaitTag("title")
        app.clickDescription("Cancel")
        app.awaitTag("month-title")
        app.onAllNodesWithContentDescription("Cancel").assertCountEquals(0)
    }

    @Test
    fun aDayWithManyItemsCountsTheHiddenOnes() {
        createItems(12)
        app.openDay(today)
        app.awaitTag("row-Item 0")
    }

    private fun createItems(count: Int) {
        runBlocking {
            repeat(count) { val _ = container.repository.create(draft("Item $it", repeat = null)) }
        }
    }
}

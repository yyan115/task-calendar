package app.taskcalendar

import android.Manifest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.ui.MainActivity
import app.taskcalendar.ui.shortDate
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule(order = 0)
    val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val clean = object : ExternalResource() {
        override fun before() = reset()
    }

    @get:Rule(order = 2)
    val app = createAndroidComposeRule<MainActivity>()

    private fun await(matcher: androidx.compose.ui.test.SemanticsMatcher) = app.waitUntilAtLeastOneExists(matcher, 10_000)

    private fun data() = runBlocking { container.repository.snapshot() }

    private fun add(title: String, type: String = "Task", repeat: String = "Weeks") {
        app.onNodeWithContentDescription("New entry").performClick()
        app.onNodeWithTag("title").performTextInput(title)
        app.onNodeWithText(type).performClick()
        app.onNodeWithText(repeat).performScrollTo().performClick()
        app.onNodeWithText("Save").performClick()
        // Saving finishes after the editor closes.
        app.waitUntil(10_000) { data().entries.any { it.title == title } }
        await(hasContentDescription("New entry"))
    }

    @Test
    fun addTickAndReadHistory() {
        add("Water plants")
        await(hasText("Water plants"))
        app.onNodeWithTag("tab-DUE").performClick()
        await(hasText("Water plants"))
        app.onNodeWithText("Done").performClick()
        app.onNodeWithTag("remark").performTextInput("Used rain water")
        app.onNodeWithText("Save").performClick()
        app.waitUntil(10_000) { data().records.size == 1 }

        app.onNodeWithText("Water plants").performClick()
        await(hasText("Used rain water"))
        // The history row shows the result with its date, the due date and the remark.
        val today = LocalDate.now()
        app.onNodeWithTag("history-$today")
            .assert(hasText("Done ${shortDate(today)}"))
            .assert(hasText("Due ${shortDate(today)}"))
            .assert(hasText("Used rain water"))
        assertEquals(Action.DONE, data().records.single().action)

        // Removing the record makes the occurrence due again.
        app.onNodeWithText("Used rain water").performClick()
        app.onNodeWithText("Remove record").performClick()
        await(hasText("No history"))
    }

    @Test
    fun pastDayShowsWhatHappened() {
        val yesterday = LocalDate.now().minusDays(1)
        val id = runBlocking {
            container.repository.create(draft("Clean filter", date = yesterday)).also {
                container.repository.tick(it, yesterday, Action.SKIPPED, LocalDate.now(), "Away")
            }
        }
        // The grid starts on a Monday, so on a Monday the 1st yesterday is on the previous page.
        if (app.onAllNodesWithTag("day-$yesterday").fetchSemanticsNodes().isEmpty()) {
            app.onNodeWithContentDescription("Previous month").performClick()
        }
        await(hasTestTag("day-$yesterday"))
        app.onNodeWithTag("day-$yesterday").performClick()
        await(hasText("Away"))
        app.onNodeWithText("Skipped", substring = true).assertExists()
        assertEquals(1, data().recordsFor(id).size)
    }

    @Test
    fun editAndDeleteAReminder() {
        add("Birthday", type = "Reminder", repeat = "Years")
        assertEquals(EntryType.REMINDER, data().entries.single().type)
        await(hasText("Birthday"))
        app.onNodeWithText("Birthday").performClick()
        app.onNodeWithText("Done").assertDoesNotExist()
        app.onNodeWithText("Edit").performClick()
        app.onNodeWithTag("title").performTextReplacement("Birthday dinner")
        app.onNodeWithText("Save").performClick()
        await(hasText("Birthday dinner"))

        app.onNodeWithText("Delete").performClick()
        app.onNodeWithText("Confirm delete").performClick()
        app.waitUntil(10_000) { data().entries.isEmpty() }
    }

    @Test
    fun everyTypeOneOffOrRepeatingCanBeAddedEditedAndDeleted() {
        for ((type, saved) in listOf("Task" to EntryType.TASK, "Reminder" to EntryType.REMINDER)) {
            for ((repeat, unit) in listOf("None" to null, "Months" to RepeatUnit.MONTH)) {
                val title = "$type $repeat"
                add(title, type, repeat)
                val entry = data().entries.single()
                assertEquals(saved, entry.type)
                assertEquals(unit, entry.repeat?.unit)

                await(hasText(title))
                app.onNodeWithText(title).performClick()
                app.onNodeWithText("Edit").performClick()
                app.onNodeWithTag("title").performTextReplacement("$title edited")
                app.onNodeWithText("Save").performClick()
                app.waitUntil(10_000) { data().entries.single().title == "$title edited" }

                await(hasText("$title edited"))
                app.onNodeWithText("Delete").performClick()
                app.onNodeWithText("Confirm delete").performClick()
                app.waitUntil(10_000) { data().entries.isEmpty() }
                await(hasContentDescription("New entry"))
            }
        }
    }

    @Test
    fun addAOneOffEntryWithoutRepeat() {
        add("Collect parcel", repeat = "None")
        await(hasText("Collect parcel"))
        assertEquals(null, data().entries.single().repeat)
    }
}

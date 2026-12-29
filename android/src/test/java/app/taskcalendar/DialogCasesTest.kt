package app.taskcalendar

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.data.Formats
import app.taskcalendar.data.TimeFormat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.test.assertEquals

private val Noon = LocalTime.NOON

/** What the dialogs refuse, and what they keep. */
@RunWith(AndroidJUnit4::class)
class DialogCasesTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    private fun entry() = data().entries.single()

    private fun event(
        title: String,
        start: LocalTime?,
        date: LocalDate = today,
    ) = runBlocking {
        val item = draft(title, EntryType.EVENT, date, null).copy(startTime = start)
        val _ = container.repository.create(item)
    }

    private fun edit(title: String) {
        app.openTab("SCHEDULE")
        app.clickTag("row-$title")
        app.clickDescription("Edit")
        app.awaitTag("editor")
    }

    private fun field(label: String) = app.onNode(hasSetTextAction() and hasText(label))

    private fun openStartTime() {
        app.onNodeWithText("Start time").performScrollTo()
        app.click("Start time")
        app.await(hasText("Minute"))
    }

    private fun type(
        hour: String,
        minute: String,
    ) {
        field("Hour").performTextReplacement(hour)
        field("Minute").performTextReplacement(minute)
        app.click("OK")
        app.waitForIdle()
    }

    @Test
    fun aTimeOutOfRangeIsNotTaken() {
        container.settings.setFormats(Formats(time = TimeFormat.H24))
        event("Call", Noon)
        edit("Call")
        openStartTime()
        type("99", "00")
        type("10", "99")
        type("", "00")
        type("10", "")
        field("Hour").performTextReplacement("123")
        field("Hour").performTextReplacement("ab")
        type("10", "30")
        app.click("Save")
        app.until { entry().startTime == LocalTime.parse("10:30") }
        assertEquals(LocalTime.parse("10:30"), entry().startTime)
    }

    @Test
    fun aTwelveHourClockNamesNoonTwelve() {
        container.settings.setFormats(Formats(time = TimeFormat.H12))
        event("Lunch", Noon)
        edit("Lunch")
        openStartTime()
        app.onNode(hasSetTextAction() and hasText("Hour")).assertExists()
        type("13", "00")
        type("0", "00")
        type("9", "15")
        app.click("Save")
        app.until { entry().startTime == LocalTime.parse("21:15") }
        assertEquals(LocalTime.parse("21:15"), entry().startTime)
    }

    private fun chooseRepeat(choice: String) {
        app.clickTag("repeat")
        app.click(choice)
        app.click("OK")
    }

    @Test
    fun aRepeatIsChosenFromTheCommonOnesOrTyped() {
        runBlocking { val _ = container.repository.create(draft("Filter")) }
        edit("Filter")
        chooseRepeat("Every day")
        chooseRepeat("Every week")
        chooseRepeat("Every month")
        chooseRepeat("Every year")
        app.clickTag("repeat")
        app.click("Custom")
        app.awaitTag("interval")
        app.onNodeWithTag("interval").performTextReplacement("")
        app.click("Days")
        app.onNodeWithTag("interval").performTextInput("2")
        app.click("OK")
        app.click("Save")
        app.until { entry().repeat == Repeat(RepeatUnit.DAY, 2) }
        assertEquals(Repeat(RepeatUnit.DAY, 2), entry().repeat)
    }

    /** Completes a new task and types [date] as the day it was done. */
    private fun completeOn(date: LocalDate) {
        runBlocking { val _ = container.repository.create(draft("Water plants")) }
        app.openDay(today)
        app.clickDescription("More options")
        app.click("Complete with remark")
        app.click("Date")
        val typed = date.format(DateTimeFormatter.ofPattern("MMddyyyy"))
        app
            .onNode(hasSetTextAction() and hasAnyAncestor(isDialog()) and hasText("Date"))
            .performTextReplacement(typed)
        app.click("OK")
        app.click("Save")
        app.until { data().records.singleOrNull() != null }
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun aCompletionDateAfterTodayBecomesToday() {
        completeOn(today.plusDays(1))
        assertEquals(today, data().records.single().actedDate)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun aCompletionDateBeforeTodayIsKept() {
        completeOn(today.minusDays(1))
        assertEquals(today.minusDays(1), data().records.single().actedDate)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun aDatePickedForAnEntryIsKept() {
        runBlocking { val _ = container.repository.create(draft("Filter")) }
        edit("Filter")
        app.onNodeWithText("Next due date").performScrollTo()
        app.click("Next due date")
        val later = today.plusWeeks(1)
        app
            .onNode(hasSetTextAction() and hasAnyAncestor(isDialog()) and hasText("Date"))
            .performTextReplacement(later.format(DateTimeFormatter.ofPattern("MMddyyyy")))
        app.click("OK")
        app.click("Save")
        app.until { entry().date == later }
        assertEquals(later, entry().date)
    }

    @Test
    fun aRepeatCanBeRemoved() {
        runBlocking { val _ = container.repository.create(draft("Filter")) }
        edit("Filter")
        app.clickTag("repeat")
        app.click("Never")
        app.click("OK")
        app.click("Save")
        app.until { entry().repeat == null }
        assertEquals(null, entry().repeat)
    }
}

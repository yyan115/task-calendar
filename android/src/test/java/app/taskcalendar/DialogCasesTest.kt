package app.taskcalendar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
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
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

private const val LONG_MILLIS = 60_000L

/** The height of an hour of the day view at the normal text size, in dp. */
private const val HOUR_DP = 56f
private const val MINUTES_PER_HOUR = 60f
private val Noon = LocalTime.NOON

/** How far the line of the history is from the edge of its row. */
private const val LINE_INSET_DP = 12

/** What the dialogs refuse, and what a tap or a swipe reaches on the calendar. */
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

    @Test
    fun aRepeatIsChosenFromTheCommonOnesOrTyped() {
        runBlocking { val _ = container.repository.create(draft("Filter")) }
        edit("Filter")
        listOf("Every day", "Every week", "Every month", "Every year").forEach { choice ->
            app.clickTag("repeat")
            app.click(choice)
            app.click("OK")
        }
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

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "+ar-ldrtl")
    fun theHistoryLineOfARightToLeftLayoutIsOnTheRight() {
        val lastWeek = today.minusWeeks(1)
        runBlocking {
            val id = container.repository.create(draft("Bins", date = lastWeek))
            val _ = container.repository.record(id, lastWeek, Action.DONE, lastWeek, "")
            val _ = container.repository.record(id, today, Action.SKIPPED, today, "")
        }
        app.openTab("SCHEDULE")
        // Opened without a touch, whose ripple a captured picture cannot hold.
        app.onNodeWithTag("row-Bins").performSemanticsAction(SemanticsActions.OnClick)
        app.awaitTag("history-$today")
        app.onNodeWithTag("history-$today").performScrollTo()
        val image = app.onNodeWithTag("history-$today").captureToImage().toPixelMap()
        val inset = (LINE_INSET_DP * context.resources.displayMetrics.density).toInt()
        val bottom = image.height - 1
        val background = image[image.width / 2, bottom]
        assertNotEquals(background, image[image.width - inset, bottom])
        assertEquals(background, image[inset, bottom])
    }

    @Test
    fun aTickThatIsNotTakenBackStays() {
        runBlocking { val _ = container.repository.create(draft("Water plants")) }
        app.openDay(today)
        app.clickDescription("Mark Water plants as done")
        app.awaitText("Marked as done")
        app.mainClock.advanceTimeBy(LONG_MILLIS)
        app.waitForIdle()
        assertEquals(1, data().records.size)
    }

    @Test
    fun aSwipeTurnsTheMonth() {
        app.awaitTag("day-$today")
        app.onNodeWithTag("day-$today").performTouchInput { swipeLeft(endX = -width * 3f) }
        app.waitForIdle()
        app.assertTitle(
            java.time.YearMonth
                .from(today)
                .plusMonths(1),
        )
    }

    /** Taps the day view at a time of tomorrow, in the left or the right half. */
    private fun tap(
        time: String,
        right: Boolean,
    ) {
        val minutes = LocalTime.parse(time).toSecondOfDay() / MINUTES_PER_HOUR
        val hour = HOUR_DP * context.resources.displayMetrics.density
        val slot = app.onNodeWithTag("slot-${today.plusDays(1)}")
        // A touch is placed from the top of the visible part, so the hours above it are taken off.
        val node = slot.fetchSemanticsNode()
        val above = node.boundsInRoot.top - node.positionInRoot.y
        println("DIAG tap $time $right now=${java.time.LocalTime.now()} above=$above bounds=${node.boundsInRoot} position=${node.positionInRoot}")
        slot.performTouchInput {
            val across = if (right) width * 3f / 4f else width / 4f
            click(Offset(across, minutes / MINUTES_PER_HOUR * hour - above))
        }
        app.waitForIdle()
    }

    private fun closeWhatOpened(tag: String) {
        try {
            app.awaitTag(tag)
        } catch (late: androidx.compose.ui.test.ComposeTimeoutException) {
            println("DIAG tree " + app.onAllNodes(androidx.compose.ui.test.isRoot()).printToString(Int.MAX_VALUE))
            val after = app.onNodeWithTag("slot-${today.plusDays(1)}").fetchSemanticsNode()
            println("DIAG after bounds=${after.boundsInRoot} position=${after.positionInRoot}")
            throw late
        }
        app.back()
        app.awaitTag("day-view")
    }

    @Test
    fun aTapReachesTheBlockUnderIt() {
        val tomorrow = today.plusDays(1)
        event("Alpha", LocalTime.parse("10:00"), tomorrow)
        event("Beta", LocalTime.parse("10:15"), tomorrow)
        app.openView("day")
        app.clickDescription("Next day")
        app.awaitTag("slot-$tomorrow")
        val _ = app.awaitStill(app.onNodeWithTag("slot-$tomorrow"))
        tap("10:05", right = false)
        closeWhatOpened("detail")
        tap("10:40", right = true)
        closeWhatOpened("detail")
        tap("10:05", right = true)
        closeWhatOpened("editor")
        tap("10:40", right = false)
        closeWhatOpened("editor")
        tap("09:00", right = false)
        closeWhatOpened("editor")
        assertEquals(2, data().entries.size)
    }
}

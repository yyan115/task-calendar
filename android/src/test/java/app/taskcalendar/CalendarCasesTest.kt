package app.taskcalendar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

private const val LONG_MILLIS = 60_000L

/** The height of an hour of the day view at the normal text size, in dp. */
private const val HOUR_DP = 56f
private const val MINUTES_PER_HOUR = 60f

/** How far the line of the history is from the edge of its row. */
private const val LINE_INSET_DP = 12

/** What a tap or a swipe reaches on the calendar and on the history. */
@RunWith(AndroidJUnit4::class)
class CalendarCasesTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    private fun event(
        title: String,
        start: LocalTime,
        date: LocalDate,
    ) = runBlocking {
        val item = draft(title, EntryType.EVENT, date, null).copy(startTime = start)
        val _ = container.repository.create(item)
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
        app.assertTitle(YearMonth.from(today).plusMonths(1))
    }

    /** Taps the day view at a time of tomorrow, in the left or the right half. */
    private fun tap(
        time: String,
        right: Boolean,
    ) {
        val minutes = LocalTime.parse(time).toSecondOfDay() / MINUTES_PER_HOUR
        val hour = HOUR_DP * context.resources.displayMetrics.density
        // The view is new after each screen that closes over it, so it has to come to rest again.
        val slot = app.awaitStill(app.onNodeWithTag("slot-${today.plusDays(1)}"))
        // A touch is placed from the top of the visible part, so the hours above it are taken off.
        val node = slot.fetchSemanticsNode()
        val above = node.boundsInRoot.top - node.positionInRoot.y
        slot.performTouchInput {
            val across = if (right) width * 3f / 4f else width / 4f
            click(Offset(across, minutes / MINUTES_PER_HOUR * hour - above))
        }
        app.waitForIdle()
    }

    private fun closeWhatOpened(tag: String) {
        app.awaitTag(tag)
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
        tap("10:05", right = false)
        closeWhatOpened("detail")
        tap("10:40", right = true)
        closeWhatOpened("detail")
        tap("10:05", right = true)
        closeWhatOpened("editor")
        tap("10:40", right = false)
        closeWhatOpened("editor")
        // Well inside the view. The hour at the top edge of it is the first to be hidden.
        tap("12:00", right = false)
        closeWhatOpened("editor")
        assertEquals(2, data().entries.size)
    }
}

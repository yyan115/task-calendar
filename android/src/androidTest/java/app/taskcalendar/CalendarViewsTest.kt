package app.taskcalendar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.EntryType
import app.taskcalendar.data.CalendarView
import app.taskcalendar.data.Formats
import app.taskcalendar.data.Settings
import app.taskcalendar.data.TimeFormat
import app.taskcalendar.data.WeekStart
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.calendar.startOfWeek
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Opens a view of the calendar from the menu in the top bar. */
internal fun App.openView(name: String) {
    clickTag("view-menu")
    clickTag("view-$name")
    awaitTag(if (name == "month") "month-title" else "$name-view")
}

internal fun timed(
    title: String,
    from: LocalTime,
    to: LocalTime?,
    date: LocalDate = LocalDate.now(),
) = runBlocking {
    container.repository.create(
        draft(title, EntryType.EVENT, date, null).copy(startTime = from, endTime = to),
    )
}

@RunWith(AndroidJUnit4::class)
class CalendarViewsTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

    @Test
    fun theWeekViewStartsOnTheChosenDay() {
        for ((start, first) in listOf(
            WeekStart.MONDAY to DayOfWeek.MONDAY,
            WeekStart.SUNDAY to DayOfWeek.SUNDAY,
            WeekStart.SATURDAY to DayOfWeek.SATURDAY,
        )) {
            container.settings.setFormats(Formats(weekStart = start))
            if (start == WeekStart.MONDAY) app.openView("week")
            val week = startOfWeek(today, first)
            app.await(hasTestTag("header-$week"))
            val positions =
                (0L until 7L).map {
                    app
                        .onNodeWithTag("header-${week.plusDays(it)}")
                        .fetchSemanticsNode()
                        .positionInRoot.x
                }
            assertEquals(
                "the days run from left to right from $first",
                positions.sorted(),
                positions,
            )
            assertEquals(7, positions.toSet().size)
        }
    }

    @Test
    fun theMonthViewStartsOnTheChosenDay() {
        container.settings.setFormats(Formats(weekStart = WeekStart.SATURDAY))
        val first = startOfWeek(YearMonth.from(today).atDay(1), DayOfWeek.SATURDAY)
        app.await(hasTestTag("day-$first"))
        val column =
            app
                .onNodeWithTag("day-$first")
                .fetchSemanticsNode()
                .positionInRoot.x
        val next =
            app
                .onNodeWithTag("day-${first.plusDays(1)}")
                .fetchSemanticsNode()
                .positionInRoot.x
        assertTrue("the first day is the leftmost", column < next)
        container.settings.setFormats(Formats(weekStart = WeekStart.MONDAY))
        val monday = startOfWeek(YearMonth.from(today).atDay(1), DayOfWeek.MONDAY)
        app.await(hasTestTag("day-$monday"))
        val x =
            app
                .onNodeWithTag("day-$monday")
                .fetchSemanticsNode()
                .positionInRoot.x
        assertEquals("the leftmost column", column, x, 2f)
    }

    @Test
    fun overlappingItemsStandSideBySide() {
        val _ = timed("Alpha", LocalTime.of(10, 0), LocalTime.of(11, 0))
        val _ = timed("Beta", LocalTime.of(10, 30), LocalTime.of(11, 30))
        val _ = timed("Gamma", LocalTime.of(14, 0), LocalTime.of(15, 0))
        app.openView("day")
        app.await(hasContentDescription("Alpha", substring = true))
        val blocks = app.onAllNodesWithTag("block").fetchSemanticsNodes()
        assertEquals(3, blocks.size)
        val slot = app.onNodeWithTag("slot-$today").fetchSemanticsNode()
        val (alpha, beta, gamma) = blocks
        // A block leaves a gap of one dp on each side.
        val gap = 2 * context.resources.displayMetrics.density
        assertEquals("two columns", slot.size.width / 2f - gap, alpha.size.width.toFloat(), 2f)
        assertEquals("two columns", slot.size.width / 2f - gap, beta.size.width.toFloat(), 2f)
        assertTrue(
            "side by side",
            beta.positionInRoot.x >= alpha.positionInRoot.x + alpha.size.width,
        )
        assertEquals(
            "alone, so the whole width",
            slot.size.width - gap,
            gamma.size.width.toFloat(),
            2f,
        )
        assertEquals(
            "starts at the same place as the day",
            slot.positionInRoot.x + gap / 2,
            gamma.positionInRoot.x,
            2f,
        )
    }

    @Test
    fun anItemWithoutAnEndTimeTakesHalfAnHour() {
        val _ = timed("Short", LocalTime.of(9, 0), null)
        app.openView("day")
        app.await(hasContentDescription("Short", substring = true))
        val block = app.onNodeWithTag("block").fetchSemanticsNode()
        val density = context.resources.displayMetrics.density
        // Half an hour, less the gap of one dp above and below.
        assertEquals((HOUR_DP / 2 - 2) * density, block.size.height.toFloat(), 3f)
    }

    @Test
    fun itemsWithoutATimeAreAboveTheHours() {
        runBlocking { container.repository.create(draft("Holiday", EntryType.EVENT, today, null)) }
        app.openView("day")
        app.awaitTag("all-day-$today")
        assertEquals(0, app.onAllNodesWithTag("block").fetchSemanticsNodes().size)
        app.onNodeWithTag("chip").assert(hasText("Holiday"))
        app.openView("week")
        app.awaitTag("all-day-$today")
    }

    @Test
    fun theCurrentTimeLineShowsOnTodayOnly() {
        app.openView("day")
        app.awaitTag("now-line")
        app.clickDescription("Next day")
        app.awaitTag("slot-${today.plusDays(1)}")
        app.waitUntil(10_000) { app.onAllNodesWithTag("now-line").fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun tappingAnEmptyPlaceStartsAnItemAtThatTime() {
        app.openView("day")
        app.awaitTag("slot-$today")
        val slot = app.onNodeWithTag("slot-$today")
        // Touches are placed within the part of the day that is on screen.
        val node = slot.fetchSemanticsNode()
        val visible = node.boundsInRoot
        val y = visible.height / 2f
        val hour = HOUR_DP * context.resources.displayMetrics.density
        val half = ((visible.top + y - node.positionInRoot.y) / hour * 2).toInt()
        val expected = LocalTime.of(half / 2, half % 2 * 30)
        slot.performTouchInput { click(Offset(width / 2f, y)) }
        app.awaitTag("editor")
        app.fillAndSave("Planning", "Event")
        val entry = data().entries.single()
        assertEquals(expected, entry.startTime)
        assertEquals(today, entry.date)
    }

    @Test
    fun tappingABlockOpensTheItem() {
        val _ = timed("Standup", LocalTime.of(10, 0), LocalTime.of(10, 45))
        app.openView("day")
        app.await(hasContentDescription("Standup", substring = true))
        app.onNodeWithTag("block").performTouchInput { click() }
        app.awaitTag("detail")
        app.onNodeWithTag("detail").assert(hasAnyDescendant(hasText("Standup")))
    }

    @Test
    fun theHeaderOfAWeekDayOpensThatDay() {
        val _ = timed("Standup", LocalTime.of(10, 0), LocalTime.of(10, 45))
        app.openView("week")
        app.awaitTag("header-$today")
        app.onNodeWithTag("header-$today").performTouchInput { click() }
        app.awaitTag("day-view")
        app.awaitTag("header-$today")
        app.assertTitle(today)
    }

    @Test
    fun theArrowsMoveByTheLengthOfTheView() {
        app.openView("day")
        app.clickDescription("Next day")
        app.awaitTag("header-${today.plusDays(1)}")
        app.clickDescription("Previous day")
        app.clickDescription("Previous day")
        app.awaitTag("header-${today.minusDays(1)}")
        app.assertTitle(today.minusDays(1))
        app.openView("week")
        val week = startOfWeek(today.minusDays(1))
        app.assertTitle(week, week.plusDays(6))
        app.clickDescription("Next week")
        app.assertTitle(week.plusWeeks(1), week.plusWeeks(1).plusDays(6))
        app.awaitTag("header-${week.plusWeeks(1)}")
        app.openView("month")
        app.clickDescription("Next month")
        app.assertTitle(YearMonth.from(today.minusDays(1).plusWeeks(1)).plusMonths(1))
    }

    @Test
    fun theTodayButtonShowsOnlyWhenAwayFromToday() {
        assertEquals(0, app.onAllNodesWithContentDescription("Today").fetchSemanticsNodes().size)
        app.clickDescription("Next month")
        app.await(hasContentDescription("Today"))
        app.onNodeWithContentDescription("Today").assert(hasText(today.dayOfMonth.toString()))
        app.clickDescription("Today")
        app.waitUntil(10_000) {
            app.onAllNodesWithContentDescription("Today").fetchSemanticsNodes().isEmpty()
        }
        app.assertTitle(YearMonth.from(today))

        app.openView("week")
        assertEquals(0, app.onAllNodesWithContentDescription("Today").fetchSemanticsNodes().size)
        app.clickDescription("Next week")
        app.await(hasContentDescription("Today"))
        app.clickDescription("Today")
        app.awaitTag("header-$today")
    }

    @Test
    fun theTitleOpensAPickerForTheMonthAndYear() {
        app.clickTag("month-title")
        app.awaitTag("month-picker")
        app.clickDescription("Next year")
        app.onNodeWithTag("picker-year").assertTextContains((today.year + 1).toString())
        app.clickTag("month-3")
        app.waitUntil(10_000) {
            app.onAllNodesWithTag("month-picker").fetchSemanticsNodes().isEmpty()
        }
        app.assertTitle(YearMonth.of(today.year + 1, 3))
        app.awaitTag("day-${YearMonth.of(today.year + 1, 3).atDay(15)}")
    }

    @Test
    fun goToDateOpensTheDatePicker() {
        app.openView("day")
        app.clickTag("month-title")
        app.awaitTag("month-picker")
        app.clickTag("go-to-date")
        app.awaitText("OK")
        app.click("OK")
        val first = YearMonth.from(today).atDay(1)
        app.awaitTag("header-$first")
    }

    @Test
    fun theViewIsRememberedFromOneStartToTheNext() {
        app.openView("week")
        assertEquals(CalendarView.WEEK, container.settings.calendarView)
        assertEquals(CalendarView.WEEK, Settings(context).calendarView)
        app.openView("day")
        assertEquals(CalendarView.DAY, Settings(context).calendarView)
    }

    @Test
    fun theTimeFormatChangesEveryTime() {
        val _ = timed("Lunch", LocalTime.of(14, 30), LocalTime.of(15, 30))
        container.settings.setFormats(Formats(time = TimeFormat.H12))
        app.openTab("SCHEDULE")
        app.awaitTag("row-Lunch")
        app
            .onNodeWithTag("row-Lunch")
            .assert(hasText("2:30", substring = true) and hasText("PM", substring = true))
        assertFalse(Display.use24Hours)
        container.settings.setFormats(Formats(time = TimeFormat.H24))
        app.waitUntil(10_000) { Display.use24Hours }
        app.onNodeWithTag("row-Lunch").assert(hasText("14:30", substring = true))
    }

    @Test
    fun theSettingsPageChangesTheFormats() {
        app.openTab("SETTINGS")
        app.clickTag("settings-date_time")
        app.clickTag("time-12")
        app.clickTag("week-sunday")
        app.waitUntil(10_000) {
            container.settings.formats.value == Formats(TimeFormat.H12, WeekStart.SUNDAY)
        }
        assertFalse(Display.use24Hours)
        assertEquals(DayOfWeek.SUNDAY, Display.firstDay)
        assertEquals(Formats(TimeFormat.H12, WeekStart.SUNDAY), Settings(context).formats.value)
        app.clickTag("time-system")
        app.clickTag("week-system")
        app.waitUntil(10_000) { container.settings.formats.value == Formats() }
    }

    @Test
    fun aTimeIsTypedOnATwelveHourClock() {
        container.settings.setFormats(Formats(time = TimeFormat.H12))
        val _ = timed("Lunch", LocalTime.of(12, 0), null)
        app.openTab("SCHEDULE")
        app.clickTag("row-Lunch")
        app.clickDescription("Edit")
        app.awaitTag("editor")
        app.onNodeWithText("Start time").performScrollTo().performClick()
        val fields = app.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        fields[0].performTextReplacement("2")
        fields[1].performTextReplacement("15")
        app.click("PM")
        app.click("OK")
        app.click("Save")
        app.waitUntil(10_000) { data().entries.single().startTime == LocalTime.of(14, 15) }
    }

    private companion object {
        /** The height of an hour at the normal text size. */
        const val HOUR_DP = 56f
    }
}

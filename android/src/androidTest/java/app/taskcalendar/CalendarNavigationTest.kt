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
import app.taskcalendar.ui.calendar.DAYS_IN_WEEK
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
import java.time.Month
import java.time.YearMonth

/** Moving through the calendar, and the settings that change how it reads. */
@RunWith(AndroidJUnit4::class)
class CalendarNavigationTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val today = LocalDate.now()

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
        app.assertTitle(week, week.plusDays(DAYS_IN_WEEK - 1L))
        app.clickDescription("Next week")
        app.assertTitle(week.plusWeeks(1), week.plusWeeks(1).plusDays(DAYS_IN_WEEK - 1L))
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
        app.until {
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
        app.until {
            app.onAllNodesWithTag("month-picker").fetchSemanticsNodes().isEmpty()
        }
        val march = YearMonth.of(today.year + 1, Month.MARCH)
        app.assertTitle(march)
        val middle = 15
        app.awaitTag("day-${march.atDay(middle)}")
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
        val _ = timed("Lunch", LocalTime.parse("14:30"), LocalTime.parse("15:30"))
        container.settings.setFormats(Formats(time = TimeFormat.H12))
        app.openTab("SCHEDULE")
        app.awaitTag("row-Lunch")
        app
            .onNodeWithTag("row-Lunch")
            .assert(hasText("2:30", substring = true) and hasText("PM", substring = true))
        assertFalse(Display.use24Hours)
        container.settings.setFormats(Formats(time = TimeFormat.H24))
        app.until { Display.use24Hours }
        app.onNodeWithTag("row-Lunch").assert(hasText("14:30", substring = true))
    }

    @Test
    fun theSettingsPageChangesTheFormats() {
        app.openTab("SETTINGS")
        app.clickTag("settings-date_time")
        app.clickTag("time-12")
        app.clickTag("week-sunday")
        app.until {
            container.settings.formats.value == Formats(TimeFormat.H12, WeekStart.SUNDAY)
        }
        assertFalse(Display.use24Hours)
        assertEquals(DayOfWeek.SUNDAY, Display.firstDay)
        assertEquals(Formats(TimeFormat.H12, WeekStart.SUNDAY), Settings(context).formats.value)
        app.clickTag("time-system")
        app.clickTag("week-system")
        app.until { container.settings.formats.value == Formats() }
    }

    @Test
    fun aTimeIsTypedOnATwelveHourClock() {
        container.settings.setFormats(Formats(time = TimeFormat.H12))
        val _ = timed("Lunch", LocalTime.parse("12:00"), null)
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
        app.until { data().entries.single().startTime == LocalTime.parse("14:15") }
    }
}

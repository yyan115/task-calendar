package app.taskcalendar

import android.text.format.DateFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.DraftError
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.data.Formats
import app.taskcalendar.data.TimeFormat
import app.taskcalendar.data.WeekStart
import app.taskcalendar.ui.Display
import app.taskcalendar.ui.calendarTitles
import app.taskcalendar.ui.dateTime
import app.taskcalendar.ui.draftErrorText
import app.taskcalendar.ui.hourLabel
import app.taskcalendar.ui.longDate
import app.taskcalendar.ui.periodName
import app.taskcalendar.ui.repeatSummary
import app.taskcalendar.ui.shortDate
import app.taskcalendar.ui.shortTime
import app.taskcalendar.ui.timeRange
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private val Today = LocalDate.parse("2027-03-01")
private val NextYear = LocalDate.parse("2028-03-01")
private val HalfPastTwo = LocalTime.parse("14:30")
private const val AFTERNOON = 14
private const val SEVERAL = 3

/** A language whose patterns use a letter that java.time does not know, one for each asked. */
@Implements(DateFormat::class)
object UnknownLetters {
    @Implementation
    @JvmStatic
    fun getBestDateTimePattern(
        // A shadow takes the parameters of the method that it replaces.
        @Suppress("UNUSED_PARAMETER") locale: Locale,
        skeleton: String,
    ): String = "J".repeat(skeleton.length)
}

/** How dates, times and rules are written. */
@RunWith(AndroidJUnit4::class)
class FormatTest {
    @Before
    fun englishOnA24HourClock() {
        Locale.setDefault(Locale.UK)
        Display.update(context, Formats(time = TimeFormat.H24, weekStart = WeekStart.SYSTEM))
    }

    @Test
    fun theWeekStartsAsTheLanguageHasIt() {
        assertEquals(DayOfWeek.MONDAY, Display.firstDay)
        Display.update(context, Formats(weekStart = WeekStart.SUNDAY))
        assertEquals(DayOfWeek.SUNDAY, Display.firstDay)
        Display.update(context, Formats(weekStart = WeekStart.SATURDAY))
        assertEquals(DayOfWeek.SATURDAY, Display.firstDay)
        Display.update(context, Formats(time = TimeFormat.SYSTEM, weekStart = WeekStart.MONDAY))
        assertEquals(DayOfWeek.MONDAY, Display.firstDay)
    }

    @Test
    fun theYearShowsOnlyWhenItIsAnother() {
        assertTrue("2028" !in shortDate(Today, Today))
        assertTrue("2028" in shortDate(NextYear, Today))
        assertTrue("2028" !in longDate(Today, Today))
        assertTrue("2028" in longDate(NextYear, Today))
    }

    @Test
    fun timesFollowTheChosenClock() {
        assertEquals("14:30", shortTime(HalfPastTwo))
        assertEquals("14:00", hourLabel(AFTERNOON))
        assertEquals("", timeRange(null, LocalTime.NOON))
        assertEquals("14:30", timeRange(HalfPastTwo, null))
        val nine = LocalTime.parse("09:00")
        assertEquals("09:00–10:00", timeRange(nine, nine.plusHours(1)))
        Display.update(context, Formats(time = TimeFormat.H12))
        assertTrue("2:30" in shortTime(HalfPastTwo))
        assertTrue("2" in hourLabel(AFTERNOON))
        assertNotEquals(periodName(false), periodName(true))
        val moment = LocalDateTime.of(Today, HalfPastTwo)
        assertTrue("2:30" in dateTime(moment))
        Display.update(context, Formats(time = TimeFormat.H24))
        assertTrue("14:30" in dateTime(moment))
    }

    @Test
    fun aTitleNamesTheMonthsThatAreShown() {
        val march = Today
        assertEquals(listOf("March", "Mar"), calendarTitles(march, march, Today))
        val nextYear = NextYear
        assertEquals(listOf("March 2028", "Mar 2028"), calendarTitles(nextYear, nextYear, Today))
        assertEquals(
            listOf("Mar – Apr", "Mar – Apr"),
            calendarTitles(march, march.plusMonths(1), Today),
        )
        assertEquals(
            "Mar – Apr 2028",
            calendarTitles(nextYear, nextYear.plusMonths(1), Today).first(),
        )
        val december = LocalDate.parse("2027-12-28")
        assertEquals(
            "Dec 2027 – Jan 2028",
            calendarTitles(december, december.plusWeeks(1), Today).first(),
        )
    }

    @Test
    @Config(shadows = [UnknownLetters::class])
    fun aPatternThatCannotBeReadFallsBackToAPlainOne() {
        Locale.setDefault(Locale.FRANCE)
        Display.update(context, Formats(time = TimeFormat.H24))
        assertEquals("14:30", shortTime(HalfPastTwo))
        assertEquals("14:00", hourLabel(AFTERNOON))
        assertTrue("14:30" in dateTime(LocalDateTime.of(Today, HalfPastTwo)))
        assertTrue("2027" in longDate(Today, LocalDate.parse("2026-01-01")))
    }

    @Test
    fun aRepeatIsWrittenInWords() {
        val resources = context.resources
        assertEquals("Never", repeatSummary(resources, null))
        val single = RepeatUnit.entries.map { repeatSummary(resources, Repeat(it, 1)) }
        assertEquals(listOf("Every day", "Every week", "Every month", "Every year"), single)
        val several = RepeatUnit.entries.map { repeatSummary(resources, Repeat(it, SEVERAL)) }
        assertEquals(
            listOf("Every 3 days", "Every 3 weeks", "Every 3 months", "Every 3 years"),
            several,
        )
    }

    @Test
    fun everyRefusalOfADraftHasItsOwnText() {
        val texts = DraftError.entries.map { draftErrorText(context.resources, it) }
        assertEquals(DraftError.entries.size, texts.toSet().size)
    }
}

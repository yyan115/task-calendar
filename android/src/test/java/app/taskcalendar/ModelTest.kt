package app.taskcalendar

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.unit.dp
import app.taskcalendar.core.DEFAULT_ALERT_TIME
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.NextDateRule
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.data.CalendarView
import app.taskcalendar.data.Palette
import app.taskcalendar.data.ThemeMode
import app.taskcalendar.ui.calendar.CellSizes
import app.taskcalendar.ui.formOf
import app.taskcalendar.ui.formSaver
import kotlinx.serialization.SerializationException
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private val Day = LocalDate.parse("2027-03-01")
private val Nine = LocalTime.parse("09:00")
private val Ten = LocalTime.parse("10:00")

/** The names that the roomy cell of these tests has room for. */
private const val ROOMY_CELL = 3

/** More items than any cell names, and too many for a count beside the day number. */
private const val MANY_ITEMS = 100

/** The form of an entry, the sizes of a day in the month and the stored codes. */
class ModelTest {
    private val scope = SaverScope { true }

    private fun newForm(time: LocalTime?) = formOf(null, emptyList(), Day, time)

    private fun entry(
        start: LocalTime?,
        repeat: Repeat?,
    ) = Entry(
        "e1",
        "Water plants",
        EntryType.TASK,
        Day,
        startTime = start,
        endTime = start?.plusHours(1),
        repeat = repeat,
        rule = NextDateRule.FROM_COMPLETION,
        alertTime = start,
        scheduleFrom = 0,
        updatedAt = 0,
    )

    @Test
    fun `a new item without a time lasts all day`() {
        val draft = newForm(null).draft()
        assertNull(draft.startTime)
        assertNull(draft.endTime)
        assertEquals(DEFAULT_ALERT_TIME, draft.alertTime)
        assertNull(draft.repeat)
    }

    @Test
    fun `a new item at a time starts and reminds then`() {
        val draft = newForm(Ten).draft()
        assertEquals(Ten, draft.startTime)
        assertEquals(Ten, draft.alertTime)
    }

    @Test
    fun `an end is kept by a timed item alone`() {
        val timed = newForm(Nine).copy(end = "10:00")
        assertEquals(Ten, timed.draft().endTime)
        assertNull(timed.copy(allDay = true).draft().endTime)
    }

    @Test
    fun `no reminder gives no reminder time and a chosen one is kept`() {
        assertNull(newForm(Nine).copy(notify = false).draft().alertTime)
        assertEquals(Ten, newForm(Nine).copy(alert = "10:00").draft().alertTime)
    }

    @Test
    fun `an edited entry fills the form with what it holds`() {
        val timed = formOf(entry(Nine, Repeat(RepeatUnit.WEEK, 2)), emptyList(), Day, null)
        assertEquals("10:00", timed.end)
        assertEquals("09:00", timed.alert)
        assertEquals(NextDateRule.FROM_COMPLETION, timed.draft().rule)
        val whole = formOf(entry(null, null), emptyList(), Day, null)
        assertNull(whole.end)
        assertNull(whole.alert)
        assertEquals(NextDateRule.FIXED, whole.draft().rule)
    }

    @Test
    fun `a form survives being saved`() {
        val form = newForm(Nine).copy(title = "Call", end = "10:00")
        val saved = with(formSaver) { scope.save(form) }
        assertEquals(form, formSaver.restore(checkNotNull(saved)))
    }

    @Test
    fun `a saved form with missing fields is refused`() {
        assertFailsWith<SerializationException> { formSaver.restore("{}") }
    }

    private fun cell(
        capacity: Int,
        dots: Boolean = false,
    ) = CellSizes(48.dp, 24.dp, capacity, dots, beside = 20.dp, character = 8.dp)

    @Test
    fun `a single line leaves room beside the number for a short count`() {
        assertEquals(true, cell(capacity = 1).countBeside(2))
        assertEquals(false, cell(capacity = 1).countBeside(1))
        assertEquals(false, cell(capacity = 1).countBeside(MANY_ITEMS))
        assertEquals(false, cell(capacity = 2).countBeside(MANY_ITEMS))
        assertEquals(false, cell(capacity = 1, dots = true).countBeside(2))
    }

    @Test
    fun `a cell names what fits and counts the rest`() {
        assertEquals(2, cell(ROOMY_CELL).names(2))
        assertEquals(1, cell(capacity = 1).names(2))
        assertEquals(2, cell(ROOMY_CELL).names(MANY_ITEMS))
    }

    @Test
    fun `an unknown stored code means the default`() {
        assertEquals(CalendarView.MONTH, CalendarView.fromCode("year"))
        assertEquals(CalendarView.WEEK, CalendarView.fromCode(CalendarView.WEEK.code))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromCode("dusk"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromCode(ThemeMode.DARK.code))
        assertEquals(Palette.NAVY, Palette.fromCode(null))
        assertEquals(Palette.FOREST, Palette.fromCode(Palette.FOREST.code))
    }
}

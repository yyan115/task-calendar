package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalTime

/** What a form accepts, on both sides of every limit. */
class DraftLimitsTest {
    private val saturday = "2027-01-02"

    private fun rejection(draft: EntryDraft): DraftError? = validate(draft)

    @Test
    fun `a title may have 200 characters`() {
        assertNull(rejection(draft(saturday, title = "a".repeat(MAX_TITLE))))
        assertEquals(
            DraftError.TITLE_TOO_LONG,
            rejection(draft(saturday, title = "a".repeat(MAX_TITLE + 1))),
        )
    }

    @Test
    fun `notes may have 5000 characters`() {
        assertNull(rejection(draft(saturday).copy(notes = "a".repeat(MAX_NOTES))))
        assertEquals(
            DraftError.NOTES_TOO_LONG,
            rejection(draft(saturday).copy(notes = "a".repeat(MAX_NOTES + 1))),
        )
    }

    @Test
    fun `years from 1900 to 2200 are accepted`() {
        assertNull(rejection(draft("1900-01-01")))
        assertNull(rejection(draft("2200-12-31")))
        assertEquals(DraftError.DATE_OUT_OF_RANGE, rejection(draft("1899-12-31")))
        assertEquals(DraftError.DATE_OUT_OF_RANGE, rejection(draft("2201-01-01")))
    }

    @Test
    fun `an interval is 1 to 999`() {
        fun every(interval: Int) = draft(saturday, Repeat(RepeatUnit.DAY, interval))
        assertNull(rejection(every(1)))
        assertNull(rejection(every(MAX_INTERVAL)))
        assertEquals(DraftError.INTERVAL_OUT_OF_RANGE, rejection(every(0)))
        assertEquals(DraftError.INTERVAL_OUT_OF_RANGE, rejection(every(MAX_INTERVAL + 1)))
    }

    @Test
    fun `an end time needs an earlier start time`() {
        fun times(
            start: String?,
            end: String?,
        ) = draft(saturday)
            .copy(
                startTime = start?.let(LocalTime::parse),
                endTime = end?.let(LocalTime::parse),
            )
        assertNull(rejection(times(null, null)))
        assertNull(rejection(times("10:00", null)))
        assertNull(rejection(times("10:00", "10:01")))
        assertEquals(DraftError.START_TIME_REQUIRED, rejection(times(null, "10:00")))
        assertEquals(DraftError.END_NOT_AFTER_START, rejection(times("10:00", "10:00")))
        assertEquals(DraftError.END_NOT_AFTER_START, rejection(times("10:00", "09:59")))
    }

    @Test
    fun `a rejected draft says why`() {
        val blank = draft(saturday, title = " ")
        val error =
            assertThrows(IllegalArgumentException::class.java) {
                val _ = createEntry("e1", blank, 1)
            }
        assertEquals("Title required", error.message)
        val update =
            assertThrows(IllegalArgumentException::class.java) {
                val _ = updateEntry(entry(saturday), blank, emptyList(), 2)
            }
        assertEquals("Title required", update.message)
    }

    @Test
    fun `invalid drafts are rejected`() {
        assertEquals(DraftError.TITLE_REQUIRED, validate(draft(saturday, title = "  ")))
        assertEquals(
            DraftError.INTERVAL_OUT_OF_RANGE,
            validate(draft(saturday, Repeat(RepeatUnit.DAY, 0))),
        )
        assertNull(validate(draft(saturday)))
    }

    @Test
    fun `long repeats default to counting from completion`() {
        assertEquals(NextDateRule.FIXED, defaultRule(weekly))
        assertEquals(NextDateRule.FIXED, defaultRule(Repeat(RepeatUnit.WEEK, interval = 3)))
        assertEquals(
            NextDateRule.FROM_COMPLETION,
            defaultRule(Repeat(RepeatUnit.WEEK, interval = 4)),
        )
        assertEquals(NextDateRule.FROM_COMPLETION, defaultRule(monthly))
        assertEquals(
            NextDateRule.FROM_COMPLETION,
            defaultRule(Repeat(RepeatUnit.DAY, interval = 90)),
        )
    }
}

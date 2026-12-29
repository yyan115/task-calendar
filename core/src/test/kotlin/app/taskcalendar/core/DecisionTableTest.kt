package app.taskcalendar.core

import org.junit.Test
import kotlin.test.assertEquals

private const val STORED_AT = 10L
private const val LATER = 20L
private const val EARLIER = 5L

private val yesNo = listOf(true, false)

/** Every column of the decision tables in requirements/requirements.toml. */
class DecisionTableTest {
    private val old = entry("2027-01-02", weekly)

    private val history =
        listOf(Record("e1", day("2027-01-09"), Action.DONE, day("2027-01-09"), 1, "", 1))

    private val columns =
        yesNo.flatMap { first ->
            yesNo.flatMap { second -> yesNo.map { third -> Triple(first, second, third) } }
        }

    /** Whether an edit with these changes starts the schedule again. */
    private fun restarts(
        newDate: Boolean,
        handled: Boolean,
        newRepeat: Boolean,
    ): Boolean {
        val typed =
            when {
                !newDate -> shownDate(old, history)
                handled -> day("2027-01-09")
                else -> day("2027-03-06")
            }
        val draft =
            EntryDraft(
                title = old.title,
                type = old.type,
                date = typed,
                repeat = if (newRepeat) monthly else old.repeat,
                rule = old.rule,
            )
        val now = old.scheduleFrom + LATER
        return updateEntry(old, draft, history, now).scheduleFrom != old.scheduleFrom
    }

    private fun replaces(
        stored: Boolean,
        dirty: Boolean,
        newer: Boolean,
    ): Boolean =
        serverReplacesLocal(if (newer) LATER else EARLIER, STORED_AT.takeIf { stored }, dirty)

    @Test
    fun `an edit starts the schedule again for a new date or a new repeat`() {
        val feasible = columns.filterNot { (newDate, handled, _) -> handled && !newDate }
        val expected =
            feasible.map { (newDate, handled, repeat) -> repeat || (newDate && !handled) }
        val found =
            feasible.map { (newDate, handled, repeat) -> restarts(newDate, handled, repeat) }
        assertEquals(expected, found)
    }

    @Test
    fun `the server copy replaces the phone copy unless a later change waits here`() {
        val expected =
            columns.map { (stored, dirty, newer) -> !stored || !dirty || newer }
        val found = columns.map { (stored, dirty, newer) -> replaces(stored, dirty, newer) }
        assertEquals(expected, found)
    }
}

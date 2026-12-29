package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Cases at the edges of the rules for editing, scheduling, history and notifications. */
class RulesTest {
    private val task = entry("2027-01-02", weekly)

    private fun edit(
        old: Entry,
        change: (EntryDraft) -> EntryDraft,
        records: List<Record> = emptyList(),
    ) = updateEntry(old, change(draft("2027-01-02", weekly)), records, millis("2027-01-03"))

    @Test
    fun `a new rule or a new type starts the schedule again`() {
        val byCompletion = edit(task, { it.copy(rule = NextDateRule.FROM_COMPLETION) })
        assertEquals(millis("2027-01-03"), byCompletion.scheduleFrom)
        val event = edit(task, { it.copy(type = EntryType.EVENT) })
        assertEquals(millis("2027-01-03"), event.scheduleFrom)
        assertEquals(task.scheduleFrom, edit(task, { it.copy(title = "Other") }).scheduleFrom)
    }

    @Test
    fun `history of other entries does not move the start of a schedule`() {
        val other = tickPending(task.copy(id = "e2"), emptyList(), "2027-01-20")
        val moved = edit(task, { it.copy(repeat = monthly) }, other)
        assertEquals(millis("2027-01-03"), moved.scheduleFrom)
        val own = tickPending(task, emptyList(), "2027-01-20")
        val after = edit(task, { it.copy(repeat = monthly) }, own)
        assertEquals(millis("2027-01-20") + 2, after.scheduleFrom)
    }

    @Test
    fun `only a task that is there has something due`() {
        assertNull(pendingDue(task.copy(type = EntryType.EVENT), emptyList()))
        assertNull(pendingDue(task.copy(deleted = true), emptyList()))
        assertEquals(day("2027-01-02"), pendingDue(task, emptyList()))
    }

    @Test
    fun `only the pending occurrence of a task can be marked`() {
        val done = Handling(Action.DONE, day("2027-01-02"))
        assertRefused(task.copy(type = EntryType.EVENT), "2027-01-02", done)
        assertRefused(task.copy(deleted = true), "2027-01-02", done)
        assertRefused(task, "2027-01-09", done)
    }

    private fun assertRefused(
        entry: Entry,
        date: String,
        handling: Handling,
    ) {
        assertThrows(IllegalArgumentException::class.java) {
            val _ = recordResult(entry, emptyList(), day(date), handling, 1)
        }
    }

    @Test
    fun `a yearly repeat counts from the day it was done`() {
        assertEquals(NextDateRule.FROM_COMPLETION, defaultRule(yearly))
        assertEquals(NextDateRule.FIXED, defaultRule(Repeat(RepeatUnit.DAY, 1)))
        assertEquals(NextDateRule.FIXED, defaultRule(null))
    }

    @Test
    fun `nothing is planned for what notifies at no time or is gone`() {
        val now = LocalDateTime.parse("2027-01-02T13:00")
        val moment = PlanningMoment(emptySet(), now, now.minusDays(1), ZoneOffset.UTC, emptySet())
        val quiet = task.copy(alertTime = null)
        val gone = task.copy(deleted = true)
        val plan = planNotifications(listOf(quiet, gone), emptyList(), moment)
        assertEquals(emptyList<Alert>(), plan.post)
        assertNull(plan.next)
    }

    @Test
    fun `a date handled later than it was due moves the next one past that day`() {
        val late = tickPending(task, emptyList(), "2027-01-20")
        assertEquals(day("2027-01-23"), pendingDue(task, late))
        assertEquals(day("2027-01-02"), pendingDue(task, late.map { it.copy(deleted = true) }))
    }

    @Test
    fun `a task done before it is due moves past its due date`() {
        val early = tickPending(task, emptyList(), "2026-12-30")
        assertEquals(day("2027-01-09"), pendingDue(task, early))
    }

    @Test
    fun `the latest handled date counts, whatever the order of the history`() {
        val first = tickPending(task, emptyList(), "2027-01-02")
        val both = tickPending(task, first, "2027-01-20")
        assertEquals(pendingDue(task, both), pendingDue(task, both.reversed()))
        assertEquals(day("2027-01-23"), pendingDue(task, both.reversed()))
    }

    @Test
    fun `a skipped occurrence shows as skipped`() {
        val records = tickPending(task, emptyList(), "2027-01-02", Action.SKIPPED)
        val day = day("2027-01-02")
        val items = calendarItems(listOf(task), records, day, day, day)
        assertEquals(listOf(ItemState.SKIPPED), items.map { it.state })
    }

    @Test
    fun `a copy that lost and is the same as the stored one is not sent back`() {
        val store = FakeStore()
        store.save(task)
        val answer = store.exchange(SyncRequest(store.serverId, store.cursor(), listOf(task)))
        assertEquals(emptyList<Entry>(), answer.entries)
    }

    @Test
    fun `an entry that this phone lacks is taken from the server`() {
        assertEquals(true, serverReplacesLocal(1, null, localDirty = true))
    }
}

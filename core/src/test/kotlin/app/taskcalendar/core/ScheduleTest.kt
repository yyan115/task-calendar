package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {
    // 2027-01-02 is a Saturday.
    private val saturday = "2027-01-02"

    @Test
    fun `a new task is due on its date`() {
        assertEquals(day(saturday), pendingDue(entry(saturday, weekly), emptyList()))
    }

    @Test
    fun `an event has no pending occurrence`() {
        assertNull(pendingDue(entry(saturday, weekly, type = EntryType.EVENT), emptyList()))
    }

    @Test
    fun `a missed weekly task stays on the first missed date`() {
        val task = entry(saturday, weekly)
        assertEquals(day(saturday), pendingDue(task, emptyList()))
        val due = dueList(listOf(task), emptyList(), day("2027-01-25"))
        assertEquals(listOf(day(saturday)), due.overdue.map { it.date })
        assertEquals(emptyList<AgendaItem>(), due.upcoming)
    }

    @Test
    fun `a fixed task ticked on time moves one week`() {
        val task = entry(saturday, weekly)
        assertEquals(day("2027-01-09"), pendingDue(task, tickPending(task, emptyList(), saturday)))
    }

    @Test
    fun `a fixed task ticked late keeps its weekday`() {
        val task = entry(saturday, weekly)
        val history = tickPending(task, emptyList(), "2027-01-22") // Friday, three weeks late
        assertEquals(day("2027-01-23"), pendingDue(task, history))
    }

    @Test
    fun `a fixed task ticked early moves past the ticked occurrence`() {
        val task = entry(saturday, weekly)
        var history = tickPending(task, emptyList(), saturday)
        history = tickPending(task, history, "2027-01-08") // due on the 9th
        assertEquals(day("2027-01-16"), pendingDue(task, history))
    }

    @Test
    fun `from completion counts from the day it was done`() {
        val task = entry("2027-01-01", quarterly, NextDateRule.FROM_COMPLETION)
        val history = tickPending(task, emptyList(), "2027-01-22")
        assertEquals(day("2027-04-22"), pendingDue(task, history))
    }

    @Test
    fun `a skip moves a from completion task on from the skip date`() {
        val task = entry("2027-01-01", monthly, NextDateRule.FROM_COMPLETION)
        val history = tickPending(task, emptyList(), "2027-01-10", Action.SKIPPED)
        assertEquals(day("2027-02-10"), pendingDue(task, history))
    }

    @Test
    fun `a skip moves a fixed task to the next date`() {
        val task = entry(saturday, weekly)
        val history = tickPending(task, emptyList(), saturday, Action.SKIPPED)
        assertEquals(day("2027-01-09"), pendingDue(task, history))
    }

    @Test
    fun `ticking early never lands on an occurrence that already has history`() {
        val every3 = Repeat(RepeatUnit.DAY, interval = 3)
        val task = entry("2027-01-08", every3, NextDateRule.FROM_COMPLETION)
        val history = tickPending(task, emptyList(), "2027-01-05")
        assertEquals(day("2027-01-09"), pendingDue(task, history))
    }

    @Test
    fun `month end days are kept`() {
        val task = entry("2027-01-31", monthly)
        var history = tickPending(task, emptyList(), "2027-01-31")
        assertEquals(day("2027-02-28"), pendingDue(task, history))
        history = tickPending(task, history, "2027-02-28")
        assertEquals(day("2027-03-31"), pendingDue(task, history))
    }

    @Test
    fun `a leap day repeats on the 28th in other years`() {
        val birthday = entry("2024-02-29", yearly, type = EntryType.EVENT)
        val dates = birthday.seriesBetween(day("2025-01-01"), day("2028-12-31"))
        assertEquals(
            listOf("2025-02-28", "2026-02-28", "2027-02-28", "2028-02-29").map(::day),
            dates,
        )
    }

    @Test
    fun `a yearly task on a leap day uses the 28th until the next leap year`() {
        val fixed = entry("2024-02-29", yearly)
        var history = tickPending(fixed, emptyList(), "2024-02-29")
        assertEquals(day("2025-02-28"), pendingDue(fixed, history))
        for (date in listOf("2025-02-28", "2026-02-28", "2027-02-28")) {
            history =
                tickPending(fixed, history, date)
        }
        assertEquals(day("2028-02-29"), pendingDue(fixed, history))

        val counted = entry("2024-02-29", yearly, NextDateRule.FROM_COMPLETION)
        assertEquals(
            day("2025-02-28"),
            pendingDue(counted, tickPending(counted, emptyList(), "2024-02-29")),
        )
    }

    @Test
    fun `a one off task ends when ticked and returns when undone`() {
        val task = entry(saturday)
        val history = tickPending(task, emptyList(), saturday)
        assertNull(pendingDue(task, history))
        assertEquals(
            day(saturday),
            pendingDue(task, history.map { undo(it, millis(saturday) + 1) }),
        )
    }

    @Test
    fun `undo then tick again keeps one record with a newer timestamp`() {
        val task = entry(saturday, weekly)
        val first = tickPending(task, emptyList(), saturday).single()
        val removed = undo(first, millis(saturday))
        val again =
            recordResult(
                task,
                listOf(removed),
                day(saturday),
                Action.SKIPPED,
                day(saturday),
                "",
                millis(saturday),
            )
        assertEquals(first.id, again.id)
        assertTrue(again.updatedAt > removed.updatedAt)
        assertEquals(false, again.deleted)
    }

    @Test
    fun `editing history keeps the tick time`() {
        val task = entry(saturday, weekly)
        val record = tickPending(task, emptyList(), saturday).single()
        val edited =
            recordResult(
                task,
                listOf(record),
                record.dueDate,
                Action.SKIPPED,
                record.actedDate,
                "away",
                0,
            )
        assertEquals(record.actedAt, edited.actedAt)
        assertEquals("away", edited.remark)
        assertTrue(edited.updatedAt > record.updatedAt)
    }

    @Test
    fun `a tick on a device with a slow clock still counts`() {
        val task = entry(saturday, weekly)
        val record =
            recordResult(task, emptyList(), day(saturday), Action.DONE, day(saturday), "", now = 0)
        assertEquals(day("2027-01-09"), pendingDue(task, listOf(record)))
    }

    @Test
    fun `renaming keeps the schedule`() {
        val task = entry(saturday, weekly)
        val history = tickPending(task, emptyList(), saturday)
        val shown = shownDate(task, history)
        val renamed =
            updateEntry(
                task,
                draft(shown.toString(), weekly, title = "Plants"),
                history,
                millis("2027-01-03"),
            )
        assertEquals(task.scheduleFrom, renamed.scheduleFrom)
        assertEquals(task.date, renamed.date)
        assertEquals(day("2027-01-09"), pendingDue(renamed, history))
    }

    @Test
    fun `saving a form opened before a tick keeps the schedule`() {
        val task = entry(saturday, monthly, NextDateRule.FROM_COMPLETION)
        // The form shows the 2nd. The task is then ticked elsewhere before the form is saved.
        val history = tickPending(task, emptyList(), saturday)
        val saved =
            updateEntry(
                task,
                draft(saturday, monthly, NextDateRule.FROM_COMPLETION, title = "Renamed"),
                history,
                millis("2027-01-03"),
            )
        assertEquals(task.scheduleFrom, saved.scheduleFrom)
        assertEquals(day("2027-02-02"), pendingDue(saved, history))
    }

    @Test
    fun `changing the date sets the next due date`() {
        val task = entry(saturday, quarterly, NextDateRule.FROM_COMPLETION)
        val history = tickPending(task, emptyList(), saturday)
        val moved =
            updateEntry(
                task,
                draft("2027-02-15", quarterly, NextDateRule.FROM_COMPLETION),
                history,
                millis("2027-01-03"),
            )
        assertEquals(day("2027-02-15"), pendingDue(moved, history))
    }

    @Test
    fun `calendar shows history, the pending date and later dates`() {
        val task = entry(saturday, weekly)
        val history = tickPending(task, emptyList(), saturday, remark = "ok")
        val items =
            calendarItems(
                listOf(task),
                history,
                day("2027-01-01"),
                day("2027-01-31"),
                day("2027-01-03"),
            )
        assertEquals(
            listOf(
                day(saturday) to ItemState.DONE,
                day("2027-01-09") to ItemState.DUE,
                day("2027-01-16") to ItemState.PLANNED,
                day("2027-01-23") to ItemState.PLANNED,
                day("2027-01-30") to ItemState.PLANNED,
            ),
            items.map { it.date to it.state },
        )
        assertEquals("ok", items.first().remark)
    }

    @Test
    fun `calendar shows a missed task once and nothing between it and today`() {
        val task = entry(saturday, weekly)
        val items =
            calendarItems(
                listOf(task),
                emptyList(),
                day("2027-01-01"),
                day("2027-01-31"),
                day("2027-01-20"),
            )
        assertEquals(
            listOf(
                day(saturday) to ItemState.OVERDUE,
                day("2027-01-23") to ItemState.PLANNED,
                day("2027-01-30") to ItemState.PLANNED,
            ),
            items.map { it.date to it.state },
        )
    }

    @Test
    fun `due list groups the next occurrence of every entry`() {
        val late = entry("2027-01-01", monthly, id = "a", title = "A")
        val now = entry("2027-01-10", id = "b", title = "B")
        val birthday = entry("2000-03-05", yearly, type = EntryType.EVENT, id = "c", title = "C")
        val past = entry("2027-01-02", type = EntryType.EVENT, id = "d", title = "D")
        val due = dueList(listOf(late, now, birthday, past), emptyList(), day("2027-01-10"))
        assertEquals(listOf("a"), due.overdue.map { it.entryId })
        assertEquals(listOf("b"), due.today.map { it.entryId })
        assertEquals(listOf(day("2027-03-05")), due.upcoming.map { it.date })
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

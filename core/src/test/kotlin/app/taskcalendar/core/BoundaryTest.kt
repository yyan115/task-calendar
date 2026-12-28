package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

private const val SENT_CURSOR = 5L
private const val ANSWERED_CURSOR = 9L

/** Values on both sides of every range in the rules, and the details carried with them. */
class BoundaryTest {
    private val saturday = "2027-01-02"

    private fun record(
        entryId: String = "e1",
        dueDate: String = saturday,
        actedAt: Long = millis(saturday),
        deleted: Boolean = false,
        remark: String = "",
    ) = Record(entryId, day(dueDate), Action.DONE, day(dueDate), actedAt, remark, actedAt, deleted)

    @Test
    fun `events are shown on each of their dates`() {
        val event = entry(saturday, weekly, type = EntryType.EVENT)
        val next = "2027-01-09"
        val items =
            calendarItems(listOf(event), emptyList(), day(saturday), day(next), day(saturday))
        assertEquals(listOf(day(saturday), day(next)), items.map { it.date })
        assertEquals(listOf(ItemState.EVENT, ItemState.EVENT), items.map { it.state })
    }

    @Test
    fun `only a repeating task keeps a next date rule`() {
        fun ruleOf(
            type: EntryType,
            repeat: Repeat?,
        ) = createEntry("e1", draft(saturday, repeat, NextDateRule.FROM_COMPLETION, type), 1).rule
        assertEquals(NextDateRule.FROM_COMPLETION, ruleOf(EntryType.TASK, weekly))
        assertEquals(NextDateRule.FIXED, ruleOf(EntryType.TASK, null))
        assertEquals(NextDateRule.FIXED, ruleOf(EntryType.EVENT, weekly))
    }

    private fun timed(
        date: String = saturday,
        repeat: Repeat? = weekly,
        type: EntryType = EntryType.TASK,
    ) = draft(date, repeat, type = type).copy(
        startTime = LocalTime.parse("14:30"),
        endTime = LocalTime.parse("15:30"),
        notes = "Bring the book",
    )

    @Test
    fun `a new entry keeps everything from the form`() {
        val madeAt = 7L
        val created = createEntry("e1", timed().copy(title = "  Library  "), madeAt)
        assertEquals("Library", created.title)
        assertEquals(LocalTime.parse("14:30"), created.startTime)
        assertEquals(LocalTime.parse("15:30"), created.endTime)
        assertEquals("Bring the book", created.notes)
        assertEquals(madeAt, created.updatedAt)
        assertFalse(created.deleted)
        // A deletion with a clock that is behind still counts as the later change.
        val deleted = deleteEntry(created, now = 1)
        assertTrue(deleted.deleted)
        assertEquals(madeAt + 1, deleted.updatedAt)
    }

    @Test
    fun `the form shows the next due date of a task and the first date of an event`() {
        val task = entry(saturday, weekly)
        assertEquals(day("2027-01-09"), shownDate(task, tickPending(task, emptyList(), saturday)))
        assertEquals(
            day(saturday),
            shownDate(entry(saturday, weekly, type = EntryType.EVENT), emptyList()),
        )
    }

    @Test
    fun `history of another entry does not affect an update`() {
        val task = entry(saturday, weekly)
        val far = millis("2030-01-01")
        val other = record(entryId = "other", dueDate = "2027-02-15", actedAt = far)
        val moved =
            updateEntry(task, draft("2027-02-15", weekly), listOf(other), millis("2027-01-03"))
        assertEquals(day("2027-02-15"), moved.date)
        assertEquals(millis("2027-01-03"), moved.scheduleFrom)
    }

    @Test
    fun `removed history does not stop a date change`() {
        val task = entry(saturday, weekly)
        val removed = record(dueDate = "2027-02-15", deleted = true)
        val moved =
            updateEntry(task, draft("2027-02-15", weekly), listOf(removed), millis("2027-01-03"))
        assertEquals(day("2027-02-15"), moved.date)
    }

    @Test
    fun `a new schedule starts after the latest completion`() {
        val task = entry(saturday, weekly)
        val ahead = record(actedAt = millis("2027-03-01"))
        val moved =
            updateEntry(task, draft("2027-02-15", weekly), listOf(ahead), millis("2027-01-03"))
        assertEquals(millis("2027-03-01") + 1, moved.scheduleFrom)
    }

    @Test
    fun `a remark may have 1000 characters`() {
        val task = entry(saturday, weekly)

        fun tick(remark: String) =
            recordResult(task, emptyList(), day(saturday), Action.DONE, day(saturday), remark, 1)
        assertEquals(MAX_REMARK, tick("a".repeat(MAX_REMARK)).remark.length)
        assertThrows(IllegalArgumentException::class.java) {
            val _ = tick("a".repeat(MAX_REMARK + 1))
        }
    }

    @Test
    fun `a record is identified by its entry and due date`() {
        assertEquals("e1:2027-01-02", record().id)
        assertEquals("e1:2027-01-02", recordId("e1", day(saturday)))
    }

    @Test
    fun `a tick recorded at the moment the schedule was set counts`() {
        val task = entry(saturday, monthly, NextDateRule.FROM_COMPLETION)
        val late =
            recordResult(
                task,
                emptyList(),
                day(saturday),
                Action.DONE,
                day("2027-01-05"),
                "",
                now = 0,
            )
        assertEquals(task.scheduleFrom, late.actedAt)
        assertEquals(day("2027-02-05"), pendingDue(task, listOf(late)))
    }

    @Test
    fun `an occurrence with history from an earlier schedule is passed over`() {
        val task = entry(saturday, weekly)
        val earlier = record(actedAt = task.scheduleFrom - 1)
        assertEquals(day("2027-01-09"), pendingDue(task, listOf(earlier)))
    }

    @Test
    fun `a range includes both of its ends`() {
        val once = entry(saturday, type = EntryType.EVENT)
        assertEquals(listOf(day(saturday)), once.seriesBetween(day(saturday), day(saturday)))
        assertEquals(
            listOf(day(saturday)),
            once.seriesBetween(day("2027-01-01"), day("2027-01-03")),
        )
        assertEquals(emptyList<Any>(), once.seriesBetween(day("2027-01-03"), day("2027-01-09")))
        assertEquals(emptyList<Any>(), once.seriesBetween(day("2026-12-01"), day("2027-01-01")))
        assertEquals(emptyList<Any>(), once.seriesBetween(day("2027-01-03"), day("2027-01-01")))
        val repeating = entry(saturday, weekly, type = EntryType.EVENT)
        assertEquals(listOf(day(saturday)), repeating.seriesBetween(day(saturday), day(saturday)))
    }

    @Test
    fun `the first and last dates of a series include the day asked for`() {
        val once = entry(saturday, type = EntryType.EVENT)
        assertEquals(day(saturday), once.firstOnOrAfter(day(saturday)))
        assertNull(once.firstOnOrAfter(day("2027-01-03")))
        assertEquals(day(saturday), once.lastOnOrBefore(day(saturday)))
        assertEquals(day(saturday), once.lastOnOrBefore(day("2027-01-05")))
        assertNull(once.lastOnOrBefore(day("2027-01-01")))
        val repeating = entry(saturday, weekly, type = EntryType.EVENT)
        assertEquals(day(saturday), repeating.lastOnOrBefore(day(saturday)))
    }

    @Test
    fun `calendar items carry the details of their entry and record`() {
        val task = createEntry("e1", timed(), millis(saturday))
        val history = tickPending(task, emptyList(), "2027-01-03")
        val done =
            calendarItems(listOf(task), history, day(saturday), day(saturday), day("2027-01-03"))
                .single()
        assertEquals(ItemState.DONE, done.state)
        assertEquals("Water plants", done.title)
        assertEquals(LocalTime.parse("14:30"), done.startTime)
        assertEquals(LocalTime.parse("15:30"), done.endTime)
        assertEquals(day("2027-01-03"), done.actedDate)
        assertEquals(weekly, done.repeat)
    }

    @Test
    fun `planned dates counted from completion stay inside the range`() {
        val task = entry(saturday, monthly, NextDateRule.FROM_COMPLETION)
        val items =
            calendarItems(
                listOf(task),
                emptyList(),
                day("2027-03-02"),
                day("2027-04-02"),
                day(saturday),
            )
        assertEquals(listOf(day("2027-03-02"), day("2027-04-02")), items.map { it.date })
    }

    @Test
    fun `the due list leaves out what is deleted and counts today as due`() {
        val task = entry(saturday, weekly)
        val gone = deleteEntry(entry(saturday, id = "gone"), 1)
        val undone = record(deleted = true)
        val ticked = entry(saturday, weekly, id = "ticked")
        val history = tickPending(ticked, emptyList(), saturday) + undone
        val due = dueList(listOf(task, gone, ticked), history, day(saturday))
        assertEquals(listOf("e1"), due.today.map { it.entryId })
        assertEquals(ItemState.DUE, due.today.single().state)
        assertEquals(listOf(day("2027-01-09")), due.upcoming.map { it.date })
        assertEquals(emptyList<AgendaItem>(), due.overdue)
        assertEquals(
            ItemState.OVERDUE,
            dueList(listOf(task), emptyList(), day("2027-01-03")).overdue.single().state,
        )
    }

    @Test
    fun `a notification due at the moment of setup is shown with its details`() {
        val event =
            createEntry(
                "e1",
                timed(type = EntryType.EVENT).copy(alertTime = LocalTime.NOON),
                millis("2027-01-01"),
            )
        val noon = LocalDateTime.parse("2027-01-02T12:00")
        val plan =
            planNotifications(listOf(event), emptyList(), emptySet(), noon, noon, ZoneOffset.UTC)
        val alert = plan.post.single()
        assertEquals("Water plants", alert.title)
        assertEquals(LocalTime.parse("14:30"), alert.startTime)
        assertEquals("e1|2027-01-02|12:00", alert.key)
        // At the moment itself the next one is a week later.
        assertEquals(LocalDateTime.parse("2027-01-09T12:00"), plan.next)
    }

    @Test
    fun `equal timestamps keep the server copy`() {
        assertTrue(serverReplacesLocal(serverUpdatedAt = 2, localUpdatedAt = 2, localDirty = true))
    }

    @Test
    fun `a sync request is checked row by row`() {
        val good = entry(saturday)
        val blank = good.copy(title = " ")
        checkSyncRequest(SyncRequest(entries = listOf(good, blank.copy(deleted = true))))
        val rejected =
            assertThrows(IllegalArgumentException::class.java) {
                checkSyncRequest(SyncRequest(entries = listOf(blank)))
            }
        assertEquals("Title required", rejected.message)
        checkSyncRequest(SyncRequest(records = listOf(record(remark = "a".repeat(MAX_REMARK)))))
        for (bad in listOf(record(remark = "a".repeat(MAX_REMARK + 1)), record(entryId = "a:b"))) {
            assertThrows(IllegalArgumentException::class.java) {
                checkSyncRequest(SyncRequest(records = listOf(bad)))
            }
        }
    }

    @Test
    fun `sync messages keep every field through JSON`() {
        // Compared with these lists, not with the message that was sent.
        val entries = listOf(entry(saturday))
        val records = listOf(record())
        val request = SyncRequest("server", SENT_CURSOR, entries, records)
        val readRequest =
            AppJson.decodeFromString(
                SyncRequest.serializer(),
                AppJson.encodeToString(SyncRequest.serializer(), request),
            )
        assertEquals("server", readRequest.serverId)
        assertEquals(SENT_CURSOR, readRequest.cursor)
        assertEquals(entries, readRequest.entries)
        assertEquals(records, readRequest.records)

        for (reset in listOf(true, false)) {
            val response = SyncResponse("server", ANSWERED_CURSOR, reset, entries, records)
            val read =
                AppJson.decodeFromString(
                    SyncResponse.serializer(),
                    AppJson.encodeToString(SyncResponse.serializer(), response),
                )
            assertEquals("server", read.serverId)
            assertEquals(ANSWERED_CURSOR, read.cursor)
            assertEquals(reset, read.reset)
            assertEquals(entries, read.entries)
            assertEquals(records, read.records)
        }
    }
}

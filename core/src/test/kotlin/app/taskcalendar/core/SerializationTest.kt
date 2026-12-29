package app.taskcalendar.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalTime

private val lean = Json { encodeDefaults = false }

private fun <T> assertSurvives(
    serializer: KSerializer<T>,
    value: T,
) {
    for (json in listOf(AppJson, lean)) {
        val text = json.encodeToString(serializer, value)
        assertEquals(value, json.decodeFromString(serializer, text))
    }
}

private fun <T> assertNeedsEveryField(serializer: KSerializer<T>) {
    assertThrows(SerializationException::class.java) {
        val _ = AppJson.decodeFromString(serializer, "{}")
    }
}

/** What the server, the web page and the phone exchange reads back as it was written. */
class SerializationTest {
    private val saturday = day("2027-01-02")
    private val morning = LocalTime.parse("09:00")
    private val later = LocalTime.parse("10:00")

    private val bare = Entry("e1", "A", EntryType.TASK, saturday, scheduleFrom = 1, updatedAt = 2)
    private val full =
        Entry(
            "e1",
            "A",
            EntryType.EVENT,
            saturday,
            morning,
            later,
            Repeat(RepeatUnit.YEAR, 2),
            NextDateRule.FROM_COMPLETION,
            morning,
            "notes",
            1,
            2,
            deleted = true,
        )

    @Test
    fun `entries survive with every optional field set or left out`() {
        assertSurvives(Entry.serializer(), bare)
        assertSurvives(Entry.serializer(), full)
        assertSurvives(Repeat.serializer(), Repeat(RepeatUnit.DAY))
        assertNeedsEveryField(Entry.serializer())
        assertNeedsEveryField(Repeat.serializer())
    }

    @Test
    fun `drafts survive with every optional field set or left out`() {
        assertSurvives(EntryDraft.serializer(), EntryDraft("A", EntryType.TASK, saturday))
        val whole =
            EntryDraft(
                "A",
                EntryType.EVENT,
                saturday,
                morning,
                later,
                Repeat(RepeatUnit.WEEK, 2),
                NextDateRule.FROM_COMPLETION,
                morning,
                "notes",
            )
        assertSurvives(EntryDraft.serializer(), whole)
        assertNeedsEveryField(EntryDraft.serializer())
    }

    @Test
    fun `history records survive with and without a remark`() {
        val record = Record("e1", saturday, Action.DONE, saturday, 1, updatedAt = 2)
        assertSurvives(Record.serializer(), record)
        assertSurvives(Record.serializer(), record.copy(remark = "kept", deleted = true))
        assertNeedsEveryField(Record.serializer())
    }

    @Test
    fun `sync messages survive empty and filled`() {
        assertSurvives(SyncRequest.serializer(), SyncRequest())
        assertSurvives(SyncRequest.serializer(), SyncRequest(serverId = "server"))
        assertSurvives(SyncRequest.serializer(), SyncRequest(cursor = 1))
        val gone = """{"serverId":null,"cursor":0,"records":[]}"""
        assertEquals(SyncRequest(), AppJson.decodeFromString(SyncRequest.serializer(), gone))
        assertSurvives(SyncRequest.serializer(), SyncRequest("server", 1, listOf(bare)))
        val records = listOf(Record("e1", saturday, Action.SKIPPED, saturday, 1, updatedAt = 2))
        assertSurvives(SyncRequest.serializer(), SyncRequest(records = records))
        val response = SyncResponse("server", 1, true, listOf(full), records)
        assertSurvives(SyncResponse.serializer(), response)
        assertNeedsEveryField(SyncResponse.serializer())
    }

    @Test
    fun `a sync request survives with any of its parts left out`() {
        val parts =
            listOf<(SyncRequest) -> SyncRequest>(
                { it.copy(serverId = "server") },
                { it.copy(cursor = 1) },
                { it.copy(entries = listOf(bare)) },
                {
                    it
                        .copy(
                            records =
                                listOf(
                                    Record("e1", saturday, Action.DONE, saturday, 1, updatedAt = 2),
                                ),
                        )
                },
            )
        assertEveryCombinationSurvives(parts)
    }

    private fun assertEveryCombinationSurvives(parts: List<(SyncRequest) -> SyncRequest>) {
        for (chosen in 0 until (1 shl parts.size)) {
            val request =
                parts.foldIndexed(SyncRequest()) { index, built, add ->
                    if (chosen and (1 shl index) == 0) built else add(built)
                }
            assertSurvives(SyncRequest.serializer(), request)
        }
    }

    @Test
    fun `exports survive with the format named or assumed`() {
        val backup = Backup(exportedAt = 1, entries = listOf(bare), records = emptyList())
        assertSurvives(Backup.serializer(), backup)
        assertSurvives(Backup.serializer(), backup.copy(format = "other", version = 0))
        assertNeedsEveryField(Backup.serializer())
    }

    @Test
    fun `lines of the calendar survive with every optional field set or left out`() {
        val line =
            AgendaItem("e1", "A", EntryType.TASK, saturday, state = ItemState.DUE)
        val whole =
            AgendaItem(
                "e1",
                "A",
                EntryType.EVENT,
                saturday,
                morning,
                later,
                ItemState.DONE,
                saturday,
                "kept",
                Repeat(RepeatUnit.MONTH, 1),
            )
        assertSurvives(AgendaItem.serializer(), line)
        assertSurvives(AgendaItem.serializer(), whole)
        assertSurvives(DueList.serializer(), DueList(listOf(line), listOf(whole), emptyList()))
        assertSurvives(ItemState.serializer(), ItemState.PLANNED)
        assertNeedsEveryField(AgendaItem.serializer())
        assertNeedsEveryField(DueList.serializer())
    }

    @Test
    fun `dates and times are written as text`() {
        assertEquals("LocalDate", LocalDateSerializer.descriptor.serialName)
        assertEquals("LocalTime", LocalTimeSerializer.descriptor.serialName)
    }
}

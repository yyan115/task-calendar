package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SENT_CURSOR = 5L
private const val ANSWERED_CURSOR = 9L

class SyncTest {
    private val saturday = "2027-01-02"

    private fun record(
        entryId: String = "e1",
        remark: String = "",
    ) = Record(
        entryId,
        day(saturday),
        Action.DONE,
        day(saturday),
        millis(saturday),
        remark,
        millis(saturday),
    )

    @Test
    fun `the latest change wins`() {
        assertTrue(incomingWins(2, null))
        assertTrue(incomingWins(2, 1))
        assertFalse(incomingWins(1, 1))
        assertFalse(incomingWins(1, 2))
    }

    @Test
    fun `a newer unsent local change is kept`() {
        assertFalse(serverReplacesLocal(serverUpdatedAt = 1, localUpdatedAt = 2, localDirty = true))
        assertTrue(serverReplacesLocal(serverUpdatedAt = 1, localUpdatedAt = 2, localDirty = false))
        assertTrue(serverReplacesLocal(serverUpdatedAt = 3, localUpdatedAt = 2, localDirty = true))
    }

    @Test
    fun `entries survive a JSON round trip`() {
        val original = entry("2027-01-02", quarterly, NextDateRule.FROM_COMPLETION)
        val json = AppJson.encodeToString(Entry.serializer(), original)
        assertEquals(original, AppJson.decodeFromString(Entry.serializer(), json))
    }

    @Test
    fun `malformed rows are rejected`() {
        val bad = entry("2027-01-02").copy(id = "a:b")
        assertThrows(IllegalArgumentException::class.java) {
            checkSyncRequest(SyncRequest(entries = listOf(bad)))
        }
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
        assertRefused(record(remark = "a".repeat(MAX_REMARK + 1)))
        assertRefused(record(entryId = "a:b"))
    }

    private fun assertRefused(bad: Record) {
        assertThrows(IllegalArgumentException::class.java) {
            checkSyncRequest(SyncRequest(records = listOf(bad)))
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

        assertResponseSurvives(true, entries, records)
        assertResponseSurvives(false, entries, records)
    }

    private fun assertResponseSurvives(
        reset: Boolean,
        entries: List<Entry>,
        records: List<Record>,
    ) {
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

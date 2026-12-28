package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The update times of a stored version and of a newer one. */
private const val FIRST = 10L
private const val LATER = 20L
private const val ID = "a"
private const val OTHER = "b"
private const val NEW_REMARK = "later"
private const val OLD_REMARK = "kept"

/** How every [SyncStore] behaves, checked through the sync rules. */
abstract class SyncStoreContract {
    /** A store with nothing in it. */
    protected abstract fun emptyStore(): SyncStore

    private val store by lazy { emptyStore() }

    private val saturday = LocalDate.parse("2027-01-02")

    private fun entry(
        id: String,
        updatedAt: Long = FIRST,
    ) = Entry(
        id = id,
        title = "Water plants",
        type = EntryType.TASK,
        date = saturday,
        scheduleFrom = 1,
        updatedAt = updatedAt,
    )

    private fun record(
        updatedAt: Long = FIRST,
        remark: String = "",
    ) = Record(
        entryId = ID,
        dueDate = saturday,
        action = Action.DONE,
        actedDate = saturday,
        actedAt = 1,
        remark = remark,
        updatedAt = updatedAt,
    )

    /** A device that has read everything so far sends [entries] and [records]. */
    private fun sendUpToDate(
        entries: List<Entry> = emptyList(),
        records: List<Record> = emptyList(),
    ) = store.exchange(SyncRequest(store.serverId, store.cursor(), entries, records))

    @Test
    fun `a missing item is not found`() {
        assertNull(store.entry(ID))
        assertNull(store.record(record().id))
    }

    @Test
    fun `the cursor grows with every write`() {
        val empty = store.cursor()
        store.save(entry(ID))
        val one = store.cursor()
        store.save(record())
        assertTrue(one > empty)
        assertTrue(store.cursor() > one)
    }

    @Test
    fun `new items are stored and answered`() {
        val answer =
            store.exchange(SyncRequest(entries = listOf(entry(ID)), records = listOf(record())))
        assertEquals(entry(ID), store.entry(ID))
        assertEquals(record(), store.record(record().id))
        assertEquals(listOf(entry(ID)), answer.entries)
        assertEquals(listOf(record()), answer.records)
        assertEquals(store.serverId, answer.serverId)
        assertEquals(store.cursor(), answer.cursor)
        assertFalse(answer.reset)
    }

    @Test
    fun `newer versions replace the stored ones`() {
        store.save(entry(ID))
        store.save(record())
        val answer = sendUpToDate(listOf(entry(ID, LATER)), listOf(record(LATER, NEW_REMARK)))
        assertEquals(entry(ID, LATER), store.entry(ID))
        assertEquals(record(LATER, NEW_REMARK), store.record(record().id))
        assertEquals(listOf(entry(ID, LATER)), answer.entries)
        assertEquals(listOf(record(LATER, NEW_REMARK)), answer.records)
    }

    @Test
    fun `older versions are refused and the stored ones answered`() {
        store.save(entry(ID, LATER))
        store.save(record(LATER, OLD_REMARK))
        val cursor = store.cursor()
        val answer = sendUpToDate(listOf(entry(ID)), listOf(record()))
        assertEquals(entry(ID, LATER), store.entry(ID))
        assertEquals(cursor, store.cursor())
        assertEquals(listOf(entry(ID, LATER)), answer.entries)
        assertEquals(listOf(record(LATER, OLD_REMARK)), answer.records)
    }

    @Test
    fun `an identical version is neither written nor answered`() {
        store.save(entry(ID))
        store.save(record())
        val cursor = store.cursor()
        val answer = sendUpToDate(listOf(entry(ID)), listOf(record()))
        assertEquals(cursor, store.cursor())
        assertEquals(emptyList<Entry>(), answer.entries)
        assertEquals(emptyList<Record>(), answer.records)
    }

    @Test
    fun `only changes after the cursor are answered`() {
        store.save(entry(ID))
        val cursor = store.cursor()
        store.save(entry(OTHER))
        val answer = store.exchange(SyncRequest(store.serverId, cursor))
        assertEquals(listOf(entry(OTHER)), answer.entries)
        assertFalse(answer.reset)
    }

    @Test
    fun `a refused item that also changed is answered once`() {
        val cursor = store.cursor()
        store.save(entry(ID, LATER))
        val answer = store.exchange(SyncRequest(store.serverId, cursor, listOf(entry(ID))))
        assertEquals(listOf(entry(ID, LATER)), answer.entries)
    }

    @Test
    fun `a cursor at the end is kept`() {
        store.save(entry(ID))
        val answer = sendUpToDate()
        assertFalse(answer.reset)
        assertEquals(emptyList<Entry>(), answer.entries)
    }

    @Test
    fun `a cursor past the end resets the device`() {
        store.save(entry(ID))
        val answer = store.exchange(SyncRequest(store.serverId, store.cursor() + 1))
        assertTrue(answer.reset)
        assertEquals(listOf(entry(ID)), answer.entries)
    }

    @Test
    fun `a device of another server is reset`() {
        store.save(entry(ID))
        val answer = store.exchange(SyncRequest("another", store.cursor()))
        assertTrue(answer.reset)
        assertEquals(listOf(entry(ID)), answer.entries)
    }

    @Test
    fun `a first sync answers everything`() {
        store.save(entry(ID))
        store.save(entry(OTHER))
        val answer = store.exchange(SyncRequest(cursor = store.cursor()))
        assertFalse(answer.reset)
        assertEquals(setOf(entry(ID), entry(OTHER)), answer.entries.toSet())
    }

    @Test
    fun `all entries and history can be listed`() {
        store.save(entry(ID))
        store.save(record())
        assertEquals(listOf(entry(ID)), store.allEntries())
        assertEquals(listOf(record()), store.allRecords())
    }
}

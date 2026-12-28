package app.taskcalendar.core

/** The server's copy of the calendar, as the sync rules see it. */
interface SyncStore {
    /** Changes when the data is replaced, so that devices send everything again. */
    val serverId: String

    /** Grows with every write. */
    fun cursor(): Long

    fun entry(id: String): Entry?

    fun record(id: String): Record?

    fun save(entry: Entry)

    fun save(record: Record)

    fun entriesAfter(cursor: Long): List<Entry>

    fun recordsAfter(cursor: Long): List<Record>
}

/** Every stored entry. Writes are numbered from one. */
fun SyncStore.allEntries(): List<Entry> = entriesAfter(0)

fun SyncStore.allRecords(): List<Record> = recordsAfter(0)

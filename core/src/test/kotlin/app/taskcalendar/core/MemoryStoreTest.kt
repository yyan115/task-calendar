package app.taskcalendar.core

/** A store held in memory, as the reference for the contract. */
internal class MemoryStore : SyncStore {
    override val serverId = "memory"
    private var written = 0L
    private val entries = mutableMapOf<String, Pair<Long, Entry>>()
    private val records = mutableMapOf<String, Pair<Long, Record>>()

    override fun cursor(): Long = written

    override fun entry(id: String): Entry? = entries[id]?.second

    override fun record(id: String): Record? = records[id]?.second

    override fun save(entry: Entry) {
        entries[entry.id] = ++written to entry
    }

    override fun save(record: Record) {
        records[record.id] = ++written to record
    }

    override fun entriesAfter(cursor: Long): List<Entry> =
        entries.values.filter { it.first > cursor }.map { it.second }

    override fun recordsAfter(cursor: Long): List<Record> =
        records.values.filter { it.first > cursor }.map { it.second }
}

class MemoryStoreTest : SyncStoreContract() {
    override fun emptyStore(): SyncStore = MemoryStore()
}

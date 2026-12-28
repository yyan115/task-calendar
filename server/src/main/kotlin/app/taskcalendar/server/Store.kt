package app.taskcalendar.server

import app.taskcalendar.core.AppJson
import app.taskcalendar.core.Entry
import app.taskcalendar.core.Record
import app.taskcalendar.core.SyncStore
import kotlinx.serialization.KSerializer
import java.util.Base64

/** A table of rows that hold their JSON form, so new fields need no table change. */
private class JsonTable<T>(
    private val db: SqlDatabase,
    private val name: String,
    private val serializer: KSerializer<T>,
) {
    private fun rows(
        where: String,
        vararg parameters: Any,
    ): List<T> =
        db.query("SELECT body FROM $name $where", *parameters) {
            AppJson.decodeFromString(serializer, it.getString(1))
        }

    fun find(id: String): T? = rows("WHERE id = ?", id).firstOrNull()

    fun matching(pattern: String): List<T> = rows("WHERE id LIKE ?", pattern)

    fun after(sequence: Long): List<T> = rows("WHERE seq > ?", sequence)

    fun put(
        id: String,
        value: T,
        sequence: Long,
    ) = db.execute(
        "INSERT INTO $name (id, body, seq) VALUES (?, ?, ?) " +
            "ON CONFLICT (id) DO UPDATE SET body = excluded.body, seq = excluded.seq",
        id,
        AppJson.encodeToString(serializer, value),
        sequence,
    )
}

/**
 * SQLite storage. Every write gets the next sequence number, which devices use as their sync
 * cursor. Callers that read, change and write do so inside [locked].
 */
class Store(
    path: String,
    /** The most pages that the database may hold, or null for no limit of its own. */
    maxPages: Int? = null,
) : SyncStore,
    AutoCloseable {
    private val db = SqlDatabase(path)
    private val entries: JsonTable<Entry>
    private val records: JsonTable<Record>

    init {
        db.execute("PRAGMA journal_mode = WAL")
        db.execute("PRAGMA busy_timeout = 5000")
        maxPages?.let { db.execute("PRAGMA max_page_count = $it") }
        db.migrate()
        entries = JsonTable(db, "entries", Entry.serializer())
        records = JsonTable(db, "records", Record.serializer())
    }

    override val serverId: String = db.meta("serverId")

    val sessions: Sessions = SessionTable(this, db)

    val secret: ByteArray = Base64.getDecoder().decode(db.meta("secret"))

    /** Reads, changes and writes without another request in between, all or nothing. */
    @Synchronized
    fun <T> locked(block: Store.() -> T): T = db.transaction { block() }

    fun recordsFor(entryId: String): List<Record> = locked { records.matching("$entryId:%") }

    override fun cursor(): Long = locked { db.meta("seq").toLong() }

    override fun entry(id: String): Entry? = locked { entries.find(id) }

    override fun record(id: String): Record? = locked { records.find(id) }

    override fun save(entry: Entry) = locked { entries.put(entry.id, entry, nextSequence()) }

    override fun save(record: Record) = locked { records.put(record.id, record, nextSequence()) }

    override fun entriesAfter(cursor: Long): List<Entry> = locked { entries.after(cursor) }

    override fun recordsAfter(cursor: Long): List<Record> = locked { records.after(cursor) }

    private fun nextSequence(): Long = (cursor() + 1).also { db.setMeta("seq", it.toString()) }

    @Synchronized
    override fun close() = db.close()
}

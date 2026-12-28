package app.taskcalendar.server

import app.taskcalendar.core.AppJson
import app.taskcalendar.core.Entry
import app.taskcalendar.core.Record
import app.taskcalendar.core.SyncRequest
import app.taskcalendar.core.SyncResponse
import app.taskcalendar.core.incomingWins
import java.security.SecureRandom
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.util.Base64
import java.util.UUID

/**
 * SQLite storage. Rows hold their JSON form, so new fields need no table change.
 * Every write gets the next sequence number, which devices use as their sync cursor.
 */
class Store(
    path: String,
) : AutoCloseable {
    private val db: Connection = DriverManager.getConnection("jdbc:sqlite:$path")

    init {
        execute("PRAGMA journal_mode = WAL")
        execute("PRAGMA busy_timeout = 5000")
        migrate()
    }

    private fun migrate() {
        val version = query("PRAGMA user_version") { it.getInt(1) }.single()
        if (version < 1) {
            transaction {
                execute("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
                execute(
                    "CREATE TABLE entries (id TEXT PRIMARY KEY, body TEXT NOT NULL, seq INTEGER NOT NULL)",
                )
                execute(
                    "CREATE TABLE records (id TEXT PRIMARY KEY, body TEXT NOT NULL, seq INTEGER NOT NULL)",
                )
                execute("CREATE INDEX entries_seq ON entries (seq)")
                execute("CREATE INDEX records_seq ON records (seq)")
                setMeta("serverId", UUID.randomUUID().toString())
                val secret = ByteArray(32).also { SecureRandom().nextBytes(it) }
                setMeta("secret", Base64.getEncoder().encodeToString(secret))
                setMeta("seq", "0")
                execute("PRAGMA user_version = 1")
            }
        }
    }

    @Synchronized
    fun serverId(): String = meta("serverId")

    @Synchronized
    fun secret(): ByteArray = Base64.getDecoder().decode(meta("secret"))

    @Synchronized
    fun entries(): List<Entry> = query("SELECT body FROM entries") { decodeEntry(it) }

    @Synchronized
    fun records(): List<Record> = query("SELECT body FROM records") { decodeRecord(it) }

    @Synchronized
    fun entry(id: String): Entry? =
        query("SELECT body FROM entries WHERE id = ?", id) { decodeEntry(it) }.firstOrNull()

    @Synchronized
    fun record(id: String): Record? =
        query("SELECT body FROM records WHERE id = ?", id) { decodeRecord(it) }.firstOrNull()

    @Synchronized
    fun recordsFor(entryId: String): List<Record> =
        query("SELECT body FROM records WHERE id LIKE ?", "$entryId:%") { decodeRecord(it) }

    /** Reads, changes and writes without another request in between. */
    @Synchronized
    fun <T> locked(block: () -> T): T = block()

    @Synchronized
    fun save(entry: Entry) = transaction { write(entry) }

    @Synchronized
    fun save(record: Record) = transaction { write(record) }

    @Synchronized
    fun sync(request: SyncRequest): SyncResponse =
        transaction {
            val reset =
                (request.serverId != null && request.serverId != serverId()) ||
                    request.cursor > sequence()
            val since = if (reset || request.serverId == null) 0L else request.cursor
            val rejectedEntries = mutableListOf<Entry>()
            val rejectedRecords = mutableListOf<Record>()

            for (incoming in request.entries) {
                val stored = entry(incoming.id)
                if (incomingWins(incoming.updatedAt, stored?.updatedAt)) {
                    write(incoming)
                } else if (stored != null && stored != incoming) {
                    rejectedEntries += stored
                }
            }
            for (incoming in request.records) {
                val stored = record(incoming.id)
                if (incomingWins(incoming.updatedAt, stored?.updatedAt)) {
                    write(incoming)
                } else if (stored != null && stored != incoming) {
                    rejectedRecords += stored
                }
            }

            val changedEntries =
                query("SELECT body FROM entries WHERE seq > ?", since) { decodeEntry(it) }
            val changedRecords =
                query("SELECT body FROM records WHERE seq > ?", since) { decodeRecord(it) }
            SyncResponse(
                serverId = serverId(),
                cursor = sequence(),
                reset = reset,
                entries = (changedEntries + rejectedEntries).distinctBy { it.id },
                records = (changedRecords + rejectedRecords).distinctBy { it.id },
            )
        }

    private fun write(entry: Entry) =
        execute(
            "INSERT INTO entries (id, body, seq) VALUES (?, ?, ?) " +
                "ON CONFLICT (id) DO UPDATE SET body = excluded.body, seq = excluded.seq",
            entry.id,
            AppJson.encodeToString(Entry.serializer(), entry),
            nextSequence(),
        )

    private fun write(record: Record) =
        execute(
            "INSERT INTO records (id, body, seq) VALUES (?, ?, ?) " +
                "ON CONFLICT (id) DO UPDATE SET body = excluded.body, seq = excluded.seq",
            record.id,
            AppJson.encodeToString(Record.serializer(), record),
            nextSequence(),
        )

    private fun decodeEntry(row: ResultSet) =
        AppJson.decodeFromString(Entry.serializer(), row.getString(1))

    private fun decodeRecord(row: ResultSet) =
        AppJson.decodeFromString(Record.serializer(), row.getString(1))

    private fun sequence(): Long = meta("seq").toLong()

    private fun nextSequence(): Long = (sequence() + 1).also { setMeta("seq", it.toString()) }

    private fun meta(key: String): String =
        query("SELECT value FROM meta WHERE key = ?", key) { it.getString(1) }.single()

    private fun setMeta(
        key: String,
        value: String,
    ) = execute(
        "INSERT INTO meta (key, value) VALUES (?, ?) ON CONFLICT (key) DO UPDATE SET value = excluded.value",
        key,
        value,
    )

    private fun execute(
        sql: String,
        vararg parameters: Any,
    ) {
        db.prepareStatement(sql).use { statement ->
            parameters.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
            statement.execute()
        }
    }

    private fun <T> query(
        sql: String,
        vararg parameters: Any,
        map: (ResultSet) -> T,
    ): List<T> =
        db.prepareStatement(sql).use { statement ->
            parameters.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
            statement.executeQuery().use { rows ->
                buildList { while (rows.next()) add(map(rows)) }
            }
        }

    private fun <T> transaction(block: () -> T): T {
        if (!db.autoCommit) return block()
        db.autoCommit = false
        try {
            val result = block()
            db.commit()
            return result
        } catch (error: Throwable) {
            db.rollback()
            throw error
        } finally {
            db.autoCommit = true
        }
    }

    @Synchronized
    override fun close() = db.close()
}

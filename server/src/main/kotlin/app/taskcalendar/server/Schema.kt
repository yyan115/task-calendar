package app.taskcalendar.server

import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

private const val SECRET_BYTES = 32

private const val SCHEMA_VERSION = 1

private val tables =
    listOf(
        "CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)",
        "CREATE TABLE entries (id TEXT PRIMARY KEY, body TEXT NOT NULL, seq INTEGER NOT NULL)",
        "CREATE TABLE records (id TEXT PRIMARY KEY, body TEXT NOT NULL, seq INTEGER NOT NULL)",
        "CREATE INDEX entries_seq ON entries (seq)",
        "CREATE INDEX records_seq ON records (seq)",
    )

/** Creates the tables of a new database, with its id and the secret that signs sessions. */
fun SqlDatabase.migrate() {
    val version = query("PRAGMA user_version") { it.getInt(1) }.single()
    if (version >= SCHEMA_VERSION) return
    transaction {
        tables.forEach { execute(it) }
        setMeta("serverId", UUID.randomUUID().toString())
        val secret = ByteArray(SECRET_BYTES).also { SecureRandom().nextBytes(it) }
        setMeta("secret", Base64.getEncoder().encodeToString(secret))
        setMeta("seq", "0")
        execute("PRAGMA user_version = $SCHEMA_VERSION")
    }
}

fun SqlDatabase.meta(key: String): String =
    query("SELECT value FROM meta WHERE key = ?", key) { it.getString(1) }.single()

fun SqlDatabase.setMeta(
    key: String,
    value: String,
) = execute(
    "INSERT INTO meta (key, value) VALUES (?, ?) " +
        "ON CONFLICT (key) DO UPDATE SET value = excluded.value",
    key,
    value,
)

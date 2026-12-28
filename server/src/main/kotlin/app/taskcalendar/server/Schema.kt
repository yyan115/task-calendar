package app.taskcalendar.server

import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

private const val SECRET_BYTES = 32

/** The tables that each version of the database adds, in order. */
private val versions =
    listOf(
        listOf(
            "CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)",
            "CREATE TABLE entries (id TEXT PRIMARY KEY, body TEXT NOT NULL, seq INTEGER NOT NULL)",
            "CREATE TABLE records (id TEXT PRIMARY KEY, body TEXT NOT NULL, seq INTEGER NOT NULL)",
            "CREATE INDEX entries_seq ON entries (seq)",
            "CREATE INDEX records_seq ON records (seq)",
        ),
        // Added tables are ignored by an earlier server, so going back stays possible.
        listOf(
            "CREATE TABLE sessions (id TEXT PRIMARY KEY, token TEXT NOT NULL UNIQUE, " +
                "created INTEGER NOT NULL, used INTEGER NOT NULL, client TEXT NOT NULL, " +
                "device TEXT NOT NULL, password TEXT NOT NULL)",
        ),
    )

private fun SqlDatabase.describe() {
    setMeta("serverId", UUID.randomUUID().toString())
    val secret = ByteArray(SECRET_BYTES).also { SecureRandom().nextBytes(it) }
    setMeta("secret", Base64.getEncoder().encodeToString(secret))
    setMeta("seq", "0")
}

/**
 * Brings a database up to the current version. A new one also gets its id and the secret that
 * marks sessions.
 */
fun SqlDatabase.migrate() {
    val version = query("PRAGMA user_version") { it.getInt(1) }.single()
    if (version >= versions.size) return
    transaction {
        versions.drop(version).forEach { tables -> tables.forEach { execute(it) } }
        if (version == 0) describe()
        execute("PRAGMA user_version = ${versions.size}")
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

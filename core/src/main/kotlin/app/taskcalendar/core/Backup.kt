package app.taskcalendar.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

const val BACKUP_FORMAT = "task-calendar"
const val BACKUP_VERSION = 1

/** Everything that an export holds. */
@Serializable
data class Backup(
    val format: String = BACKUP_FORMAT,
    val version: Int = BACKUP_VERSION,
    val exportedAt: Long,
    val entries: List<Entry>,
    val records: List<Record>,
)

enum class BackupProblem { NOT_AN_EXPORT, NEWER_VERSION, INVALID }

class BackupException(
    val problem: BackupProblem,
) : Exception(problem.name)

/** The text of an export. Deleted entries and history are left out. */
fun writeBackup(
    entries: List<Entry>,
    records: List<Record>,
    now: Long,
): String =
    AppJson.encodeToString(
        Backup.serializer(),
        Backup(
            exportedAt = now,
            entries = entries.filter { !it.deleted },
            records = records.filter { !it.deleted },
        ),
    )

private fun decode(text: String): Backup? =
    try {
        AppJson.decodeFromString(Backup.serializer(), text)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

/** Why a decoded export cannot be imported, or null when it can. */
private fun problemOf(backup: Backup): BackupProblem? =
    when {
        backup.format != BACKUP_FORMAT -> BackupProblem.NOT_AN_EXPORT
        backup.version > BACKUP_VERSION -> BackupProblem.NEWER_VERSION
        !hasValidRows(backup) -> BackupProblem.INVALID
        else -> null
    }

private fun hasValidRows(backup: Backup): Boolean =
    try {
        checkSyncRequest(SyncRequest(entries = backup.entries, records = backup.records))
        true
    } catch (_: IllegalArgumentException) {
        false
    }

/** Reads an export, and throws a [BackupException] for a file that cannot be imported. */
fun readBackup(text: String): Backup {
    val backup = decode(text) ?: throw BackupException(BackupProblem.NOT_AN_EXPORT)
    problemOf(backup)?.let { throw BackupException(it) }
    return backup
}

/** What an import writes. */
data class ImportPlan(
    val entries: List<Entry>,
    val records: List<Record>,
)

/**
 * The entries and history of an export that are new, or edited later than the stored copy.
 * Nothing is deleted, and history of an entry that does not exist is left out.
 */
fun planImport(
    backup: Backup,
    storedEntries: Map<String, Entry>,
    storedRecords: Map<String, Record>,
): ImportPlan {
    val entries =
        backup.entries.filter {
            !it.deleted && incomingWins(it.updatedAt, storedEntries[it.id]?.updatedAt)
        }
    val known = storedEntries.values.filter { !it.deleted }.map { it.id } + entries.map { it.id }
    val records =
        backup.records.filter {
            !it.deleted && it.entryId in known &&
                incomingWins(it.updatedAt, storedRecords[it.id]?.updatedAt)
        }
    return ImportPlan(entries, records)
}

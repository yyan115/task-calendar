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

/** Reads an export, and throws a [BackupException] for a file that cannot be imported. */
fun readBackup(text: String): Backup {
    val backup =
        try {
            AppJson.decodeFromString(Backup.serializer(), text)
        } catch (_: SerializationException) {
            throw BackupException(BackupProblem.NOT_AN_EXPORT)
        } catch (_: IllegalArgumentException) {
            throw BackupException(BackupProblem.NOT_AN_EXPORT)
        }
    if (backup.format != BACKUP_FORMAT) throw BackupException(BackupProblem.NOT_AN_EXPORT)
    if (backup.version > BACKUP_VERSION) throw BackupException(BackupProblem.NEWER_VERSION)
    try {
        checkSyncRequest(SyncRequest(entries = backup.entries, records = backup.records))
    } catch (_: IllegalArgumentException) {
        throw BackupException(BackupProblem.INVALID)
    }
    return backup
}

/** What an import writes. */
data class ImportPlan(
    val entries: List<Entry>,
    val records: List<Record>,
)

/**
 * The entries and history of an export that are new, or edited later than the stored copy. Nothing is
 * deleted, and history of an entry that does not exist is left out.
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

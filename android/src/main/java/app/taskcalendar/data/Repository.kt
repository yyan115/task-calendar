package app.taskcalendar.data

import androidx.room.withTransaction
import app.taskcalendar.core.Action
import app.taskcalendar.core.Backup
import app.taskcalendar.core.BackupException
import app.taskcalendar.core.BackupProblem
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.Handling
import app.taskcalendar.core.ImportPlan
import app.taskcalendar.core.Record
import app.taskcalendar.core.createEntry
import app.taskcalendar.core.deleteEntry
import app.taskcalendar.core.planImport
import app.taskcalendar.core.readBackup
import app.taskcalendar.core.recordId
import app.taskcalendar.core.recordResult
import app.taskcalendar.core.updateEntry
import app.taskcalendar.core.writeBackup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.util.UUID
import app.taskcalendar.core.undo as undoRecord

/** Entries and history that have not been deleted. */
data class CalendarData(
    val entries: List<Entry> = emptyList(),
    val records: List<Record> = emptyList(),
) {
    fun entry(id: String): Entry? = entries.find { it.id == id }

    fun recordsFor(id: String): List<Record> = records.filter { it.entryId == id }
}

internal fun calendarData(
    entries: List<EntryRow>,
    records: List<RecordRow>,
) = CalendarData(
    entries.map { it.decode() }.filter { !it.deleted },
    records.map { it.decode() }.filter { !it.deleted },
)

class ExportedFile(
    val text: String,
    val entries: Int,
)

/** What happened to a file that a person asked to import. */
sealed interface ImportOutcome {
    class Done(
        val entries: Int,
        val records: Int,
    ) : ImportOutcome

    class Failed(
        val problem: BackupProblem,
    ) : ImportOutcome
}

/** All changes made on this phone. The rules themselves live in the shared core module. */
class Repository(
    private val database: AppDatabase,
    private val onChanged: suspend () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val entries = database.entryDao()
    private val records = database.recordDao()

    val data: Flow<CalendarData> =
        combine(entries.getEntriesStream(), records.getRecordsStream(), ::calendarData)

    suspend fun snapshot(): CalendarData =
        database.withTransaction { calendarData(entries.all(), records.all()) }

    /** The text of an export of everything that is not deleted, and how many entries it holds. */
    suspend fun exportBackup(): ExportedFile {
        val current = snapshot()
        return ExportedFile(
            writeBackup(current.entries, current.records, clock()),
            current.entries.size,
        )
    }

    /** Adds what the text of an export holds, or says why it cannot. */
    suspend fun importText(text: String): ImportOutcome =
        try {
            val plan = importBackup(readBackup(text))
            ImportOutcome.Done(plan.entries.size, plan.records.size)
        } catch (refused: BackupException) {
            ImportOutcome.Failed(refused.problem)
        }

    /**
     * Adds what an export holds. A stored item is replaced only by a later edit of the same item.
     */
    suspend fun importBackup(backup: Backup): ImportPlan {
        val plan =
            database.withTransaction {
                val storedEntries = entries.all().map { it.decode() }.associateBy { it.id }
                val storedRecords = records.all().map { it.decode() }.associateBy { it.id }
                planImport(backup, storedEntries, storedRecords).also { plan ->
                    plan.entries.forEach { entries.put(EntryRow.of(it, dirty = true)) }
                    plan.records.forEach { records.put(RecordRow.of(it, dirty = true)) }
                }
            }
        onChanged()
        return plan
    }

    suspend fun create(draft: EntryDraft): String {
        val entry = createEntry(UUID.randomUUID().toString(), draft, clock())
        entries.put(EntryRow.of(entry, dirty = true))
        onChanged()
        return entry.id
    }

    suspend fun update(
        id: String,
        draft: EntryDraft,
    ) = change(id) { entry ->
        val history = history(id)
        entries.put(EntryRow.of(updateEntry(entry, draft, history, clock()), dirty = true))
        true
    }

    suspend fun delete(id: String) =
        change(id) { entry ->
            entries.put(EntryRow.of(deleteEntry(entry, clock()), dirty = true))
            true
        }

    /** Returns false when the occurrence is no longer due, for example when completed elsewhere. */
    suspend fun record(
        id: String,
        dueDate: LocalDate,
        action: Action,
        actedDate: LocalDate,
        remark: String,
    ): Boolean =
        change(id) { entry ->
            val history = history(id)
            val result =
                runCatching {
                    recordResult(
                        entry,
                        history,
                        dueDate,
                        Handling(action, actedDate, remark),
                        clock(),
                    )
                }.getOrNull() ?: return@change false
            records.put(RecordRow.of(result, dirty = true))
            true
        }

    suspend fun undo(
        id: String,
        dueDate: LocalDate,
    ) = change(id) {
        val record =
            records.find(recordId(id, dueDate))?.let { row ->
                row.decode().takeIf { !it.deleted }
            } ?: return@change false
        records.put(RecordRow.of(undoRecord(record, clock()), dirty = true))
        true
    }

    private suspend fun history(id: String): List<Record> = records.of(id).map { it.decode() }

    private suspend fun change(
        id: String,
        block: suspend (Entry) -> Boolean,
    ): Boolean {
        val changed =
            database.withTransaction {
                val entry = entries.find(id)?.let { row -> row.decode().takeIf { !it.deleted } }
                entry != null && block(entry)
            }
        // Replan even after a refused change, so an out-of-date notification is removed.
        onChanged()
        return changed
    }
}

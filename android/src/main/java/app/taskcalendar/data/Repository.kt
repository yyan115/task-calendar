package app.taskcalendar.data

import androidx.room.withTransaction
import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.Record
import app.taskcalendar.core.createEntry
import app.taskcalendar.core.deleteEntry
import app.taskcalendar.core.recordId
import app.taskcalendar.core.tick as tickOccurrence
import app.taskcalendar.core.undo as undoRecord
import app.taskcalendar.core.updateEntry
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Entries and history that have not been deleted. */
data class CalendarData(val entries: List<Entry> = emptyList(), val records: List<Record> = emptyList()) {
    fun entry(id: String): Entry? = entries.find { it.id == id }

    fun recordsFor(id: String): List<Record> = records.filter { it.entryId == id }
}

private fun calendarData(entries: List<EntryRow>, records: List<RecordRow>) = CalendarData(
    entries.map { it.decode() }.filter { !it.deleted },
    records.map { it.decode() }.filter { !it.deleted },
)

/** All changes made on this phone. The rules themselves live in the shared core module. */
class Repository(
    private val database: AppDatabase,
    private val onChanged: suspend () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = database.dao()

    val data: Flow<CalendarData> = combine(dao.entriesFlow(), dao.recordsFlow(), ::calendarData)

    suspend fun snapshot(): CalendarData = database.withTransaction { calendarData(dao.entries(), dao.records()) }

    suspend fun create(draft: EntryDraft): String {
        val entry = createEntry(UUID.randomUUID().toString(), draft, clock())
        dao.put(EntryRow.of(entry, dirty = true))
        onChanged()
        return entry.id
    }

    suspend fun update(id: String, draft: EntryDraft) = change(id) { entry ->
        val records = dao.recordsFor(id).map { it.decode() }
        dao.put(EntryRow.of(updateEntry(entry, draft, records, clock()), dirty = true))
        true
    }

    suspend fun delete(id: String) = change(id) { entry ->
        dao.put(EntryRow.of(deleteEntry(entry, clock()), dirty = true))
        true
    }

    /** Returns false when the occurrence is no longer due, for example after a tick elsewhere. */
    suspend fun tick(id: String, dueDate: LocalDate, action: Action, actedDate: LocalDate, remark: String): Boolean =
        change(id) { entry ->
            val records = dao.recordsFor(id).map { it.decode() }
            val record = runCatching { tickOccurrence(entry, records, dueDate, action, actedDate, remark, clock()) }
                .getOrNull() ?: return@change false
            dao.put(RecordRow.of(record, dirty = true))
            true
        }

    suspend fun undo(id: String, dueDate: LocalDate) = change(id) {
        val record = dao.record(recordId(id, dueDate))?.decode()?.takeIf { !it.deleted } ?: return@change false
        dao.put(RecordRow.of(undoRecord(record, clock()), dirty = true))
        true
    }

    private suspend fun change(id: String, block: suspend (Entry) -> Boolean): Boolean {
        val changed = database.withTransaction {
            val entry = dao.entry(id)?.decode()?.takeIf { !it.deleted }
            entry != null && block(entry)
        }
        // Replan even after a refused change, so an out-of-date notification is removed.
        onChanged()
        return changed
    }
}

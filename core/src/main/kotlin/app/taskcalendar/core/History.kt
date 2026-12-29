package app.taskcalendar.core

import java.time.LocalDate

/**
 * Marks an occurrence done or skipped, or edits an existing history record.
 * Throws when [dueDate] is neither the pending occurrence nor an existing record.
 */
fun recordResult(
    entry: Entry,
    records: List<Record>,
    dueDate: LocalDate,
    handling: Handling,
    now: Long,
): Record {
    require(entry.type == EntryType.TASK && !entry.deleted) { "Not a task" }
    require(handling.remark.length <= MAX_REMARK) { "Remark too long" }
    val existing = records.find { it.entryId == entry.id && it.dueDate == dueDate }
    if (existing != null && !existing.deleted) {
        // Editing history keeps the original completion time, so scheduling order is unchanged.
        return existing.copy(
            action = handling.action,
            actedDate = handling.actedDate,
            remark = handling.remark.trim(),
            updatedAt = after(existing.updatedAt, now),
        )
    }
    require(dueDate == pendingDue(entry, records)) { "Occurrence is no longer due" }
    return Record(
        entryId = entry.id,
        dueDate = dueDate,
        action = handling.action,
        actedDate = handling.actedDate,
        actedAt = maxOf(now, entry.scheduleFrom),
        remark = handling.remark.trim(),
        updatedAt = after(existing?.updatedAt ?: 0L, now),
    )
}

/** Removes a history record. The occurrence becomes due again if nothing later was handled. */
fun undo(
    record: Record,
    now: Long,
): Record = record.copy(deleted = true, updatedAt = after(record.updatedAt, now))

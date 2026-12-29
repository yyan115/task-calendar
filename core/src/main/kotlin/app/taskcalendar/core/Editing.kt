package app.taskcalendar.core

import java.time.LocalDate

private fun EntryDraft.isRepeatingTask(): Boolean = type == EntryType.TASK && repeat != null

private fun normalize(draft: EntryDraft): EntryDraft =
    draft.copy(
        title = draft.title.trim(),
        notes = draft.notes.trim(),
        endTime = draft.endTime.takeIf { draft.startTime != null },
        rule = draft.rule.takeIf { draft.isRepeatingTask() } ?: NextDateRule.FIXED,
    )

/** A timestamp newer than the version being replaced, even if this device's clock is behind. */
internal fun after(
    previous: Long,
    now: Long,
): Long = maxOf(now, previous + 1)

fun createEntry(
    id: String,
    draft: EntryDraft,
    now: Long,
): Entry {
    validate(draft)?.let { throw IllegalArgumentException(it.message) }
    val d = normalize(draft)
    return Entry(
        id = id,
        title = d.title,
        type = d.type,
        date = d.date,
        startTime = d.startTime,
        endTime = d.endTime,
        repeat = d.repeat,
        rule = d.rule,
        alertTime = d.alertTime,
        notes = d.notes,
        scheduleFrom = now,
        updatedAt = now,
    )
}

/** The date an editing form shows: the next due date for a task, otherwise the entry date. */
fun shownDate(
    entry: Entry,
    records: List<Record>,
): LocalDate = pendingDue(entry, records) ?: entry.date

/** Whether an edit starts the schedule again, which forgets the effect of older history. */
private fun reschedules(
    old: Entry,
    draft: EntryDraft,
    records: List<Record>,
): Boolean {
    // A date that already has history was not typed as a new next date. It is what the form
    // showed before the occurrence was completed on another device.
    val handled = records.any { it.entryId == old.id && !it.deleted && it.dueDate == draft.date }
    val moved = draft.date != shownDate(old, records) && !handled
    val changed = draft.repeat != old.repeat || draft.rule != old.rule || draft.type != old.type
    return moved || changed
}

private fun nextScheduleStart(
    old: Entry,
    records: List<Record>,
    now: Long,
): Long {
    val lastActed =
        records
            .filter { it.entryId == old.id }
            .fold(0L) { latest, record -> maxOf(latest, record.actedAt) }
    return maxOf(after(old.scheduleFrom, now), lastActed + 1)
}

fun updateEntry(
    old: Entry,
    draft: EntryDraft,
    records: List<Record>,
    now: Long,
): Entry {
    validate(draft)?.let { throw IllegalArgumentException(it.message) }
    val d = normalize(draft)
    val reschedule = reschedules(old, d, records)
    return old.copy(
        title = d.title,
        type = d.type,
        date = if (reschedule) d.date else old.date,
        startTime = d.startTime,
        endTime = d.endTime,
        repeat = d.repeat,
        rule = d.rule,
        alertTime = d.alertTime,
        notes = d.notes,
        scheduleFrom = if (reschedule) nextScheduleStart(old, records, now) else old.scheduleFrom,
        updatedAt = after(old.updatedAt, now),
    )
}

fun deleteEntry(
    old: Entry,
    now: Long,
): Entry = old.copy(deleted = true, updatedAt = after(old.updatedAt, now))

package app.taskcalendar.core

import java.time.LocalDate
import java.time.LocalTime

const val MAX_TITLE = 200
const val MAX_NOTES = 5000
const val MAX_REMARK = 1000
const val MAX_INTERVAL = 999

val DEFAULT_ALERT_TIME: LocalTime = LocalTime.NOON

/** Repeats of four weeks or longer count from the completion date unless changed. */
fun defaultRule(repeat: Repeat?): NextDateRule {
    if (repeat == null) return NextDateRule.FIXED
    val days =
        when (repeat.unit) {
            RepeatUnit.DAY -> 1
            RepeatUnit.WEEK -> 7
            RepeatUnit.MONTH -> 30
            RepeatUnit.YEAR -> 365
        } * repeat.interval
    return if (days >= 28) NextDateRule.FROM_COMPLETION else NextDateRule.FIXED
}

/** Why a draft cannot be saved. [message] is the English text sent by the server. */
enum class DraftError(
    val message: String,
) {
    TITLE_REQUIRED("Title required"),
    TITLE_TOO_LONG("Title too long"),
    NOTES_TOO_LONG("Notes too long"),
    DATE_OUT_OF_RANGE("Date out of range"),
    INTERVAL_OUT_OF_RANGE("Repeat interval must be 1 to $MAX_INTERVAL"),
    START_TIME_REQUIRED("Start time required"),
    END_NOT_AFTER_START("End time must be after start time"),
}

/** Returns the first problem, or null when the draft can be saved. */
fun validate(draft: EntryDraft): DraftError? {
    val interval = draft.repeat?.interval
    val start = draft.startTime
    val end = draft.endTime
    return when {
        draft.title.isBlank() -> DraftError.TITLE_REQUIRED
        draft.title.trim().length > MAX_TITLE -> DraftError.TITLE_TOO_LONG
        draft.notes.length > MAX_NOTES -> DraftError.NOTES_TOO_LONG
        draft.date.year !in 1900..2200 -> DraftError.DATE_OUT_OF_RANGE
        interval != null && interval !in 1..MAX_INTERVAL -> DraftError.INTERVAL_OUT_OF_RANGE
        end != null && start == null -> DraftError.START_TIME_REQUIRED
        end != null && start != null && end <= start -> DraftError.END_NOT_AFTER_START
        else -> null
    }
}

private fun normalize(draft: EntryDraft): EntryDraft =
    draft.copy(
        title = draft.title.trim(),
        notes = draft.notes.trim(),
        endTime = draft.endTime.takeIf { draft.startTime != null },
        rule =
            if (draft.type == EntryType.TASK &&
                draft.repeat != null
            ) {
                draft.rule
            } else {
                NextDateRule.FIXED
            },
    )

/** A timestamp newer than the version being replaced, even if this device's clock is behind. */
private fun after(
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

fun updateEntry(
    old: Entry,
    draft: EntryDraft,
    records: List<Record>,
    now: Long,
): Entry {
    validate(draft)?.let { throw IllegalArgumentException(it.message) }
    val d = normalize(draft)
    // A date that already has history was not typed as a new next date. It is what the form
    // showed before the occurrence was completed on another device.
    val handled = records.any { it.entryId == old.id && !it.deleted && it.dueDate == d.date }
    val moved = d.date != shownDate(old, records) && !handled
    val reschedule = moved || d.repeat != old.repeat || d.rule != old.rule || d.type != old.type
    val lastActed = records.filter { it.entryId == old.id }.maxOfOrNull { it.actedAt } ?: 0L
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
        scheduleFrom =
            if (reschedule) {
                maxOf(after(old.scheduleFrom, now), lastActed + 1)
            } else {
                old.scheduleFrom
            },
        updatedAt = after(old.updatedAt, now),
    )
}

fun deleteEntry(
    old: Entry,
    now: Long,
): Entry = old.copy(deleted = true, updatedAt = after(old.updatedAt, now))

/**
 * Marks an occurrence done or skipped, or edits an existing history record.
 * Throws when [dueDate] is neither the pending occurrence nor an existing record.
 */
fun recordResult(
    entry: Entry,
    records: List<Record>,
    dueDate: LocalDate,
    action: Action,
    actedDate: LocalDate,
    remark: String,
    now: Long,
): Record {
    require(entry.type == EntryType.TASK && !entry.deleted) { "Not a task" }
    require(remark.length <= MAX_REMARK) { "Remark too long" }
    val existing = records.find { it.entryId == entry.id && it.dueDate == dueDate }
    if (existing != null && !existing.deleted) {
        // Editing history keeps the original completion time, so scheduling order is unchanged.
        return existing.copy(
            action = action,
            actedDate = actedDate,
            remark = remark.trim(),
            updatedAt = after(existing.updatedAt, now),
        )
    }
    require(dueDate == pendingDue(entry, records)) { "Occurrence is no longer due" }
    return Record(
        entryId = entry.id,
        dueDate = dueDate,
        action = action,
        actedDate = actedDate,
        actedAt = maxOf(now, entry.scheduleFrom),
        remark = remark.trim(),
        updatedAt = after(existing?.updatedAt ?: 0L, now),
    )
}

/** Removes a history record. The occurrence becomes due again if nothing later was handled. */
fun undo(
    record: Record,
    now: Long,
): Record = record.copy(deleted = true, updatedAt = after(record.updatedAt, now))

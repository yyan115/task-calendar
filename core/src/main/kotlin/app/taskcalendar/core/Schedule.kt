package app.taskcalendar.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The date [steps] intervals after [anchor]. Counting from the anchor keeps month-end days. */
fun Repeat.addTo(
    anchor: LocalDate,
    steps: Long,
): LocalDate {
    val amount = steps * interval
    return when (unit) {
        RepeatUnit.DAY -> anchor.plusDays(amount)
        RepeatUnit.WEEK -> anchor.plusWeeks(amount)
        RepeatUnit.MONTH -> anchor.plusMonths(amount)
        RepeatUnit.YEAR -> anchor.plusYears(amount)
    }
}

/** Index of the first occurrence on or after [date]. The anchor has index 0. */
fun Repeat.firstIndexOnOrAfter(
    anchor: LocalDate,
    date: LocalDate,
): Long {
    if (date <= anchor) return 0
    val chrono =
        when (unit) {
            RepeatUnit.DAY -> ChronoUnit.DAYS
            RepeatUnit.WEEK -> ChronoUnit.WEEKS
            RepeatUnit.MONTH -> ChronoUnit.MONTHS
            RepeatUnit.YEAR -> ChronoUnit.YEARS
        }
    var index = maxOf(0L, chrono.between(anchor, date) / interval - 1)
    while (addTo(anchor, index) < date) index++
    return index
}

/** Dates of the entry's fixed series within [from]..[to]. */
fun Entry.seriesBetween(
    from: LocalDate,
    to: LocalDate,
): List<LocalDate> {
    if (from > to) return emptyList()
    val repeat = repeat ?: return if (date in from..to) listOf(date) else emptyList()
    val result = mutableListOf<LocalDate>()
    var index = repeat.firstIndexOnOrAfter(date, from)
    while (true) {
        val next = repeat.addTo(date, index++)
        if (next > to) return result
        result += next
    }
}

/** First date of the fixed series on or after [from]. */
fun Entry.firstOnOrAfter(from: LocalDate): LocalDate? {
    val repeat = repeat ?: return date.takeIf { it >= from }
    return repeat.addTo(date, repeat.firstIndexOnOrAfter(date, from))
}

/** Last date of the fixed series on or before [until]. */
fun Entry.lastOnOrBefore(until: LocalDate): LocalDate? {
    if (date > until) return null
    val repeat = repeat ?: return date
    val after = repeat.firstIndexOnOrAfter(date, until.plusDays(1))
    return repeat.addTo(date, after - 1)
}

/**
 * The occurrence of a task that is waiting to be done or skipped, or null when there is none.
 * Missed occurrences collapse into this single one.
 */
fun pendingDue(
    entry: Entry,
    records: List<Record>,
): LocalDate? {
    if (entry.type != EntryType.TASK || entry.deleted) return null
    val live = records.filter { it.entryId == entry.id && !it.deleted }
    val taken = live.mapTo(HashSet()) { it.dueDate }
    val counting = live.filter { it.actedAt >= entry.scheduleFrom }
    val repeat =
        entry.repeat
            ?: return entry.date.takeIf { counting.isEmpty() && it !in taken }

    if (entry.rule == NextDateRule.FROM_COMPLETION) {
        var due =
            if (counting.isEmpty()) {
                entry.date
            } else {
                repeat
                    .addTo(counting.maxOf { it.actedDate }, 1)
            }
        while (due in taken) due = due.plusDays(1)
        return due
    }

    // Fixed schedule: the first date after both the last handled occurrence and the day it was handled.
    val from =
        if (counting.isEmpty()) {
            entry.date
        } else {
            counting.maxOf { maxOf(it.dueDate, it.actedDate) }.plusDays(1)
        }
    var index = repeat.firstIndexOnOrAfter(entry.date, from)
    while (repeat.addTo(entry.date, index) in taken) index++
    return repeat.addTo(entry.date, index)
}

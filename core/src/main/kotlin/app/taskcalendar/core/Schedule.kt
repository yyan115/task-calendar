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

private const val ESTIMATE_SLACK = 2L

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
    val estimate = maxOf(0L, chrono.between(anchor, date) / interval - 1)
    // The estimate is at most two steps short.
    return (estimate..estimate + ESTIMATE_SLACK).first { addTo(anchor, it) >= date }
}

/** Dates of the entry's fixed series within [from]..[to]. */
fun Entry.seriesBetween(
    from: LocalDate,
    to: LocalDate,
): List<LocalDate> {
    if (from > to) return emptyList()
    val repeat = repeat ?: return if (date in from..to) listOf(date) else emptyList()
    return generateSequence(repeat.firstIndexOnOrAfter(date, from)) { it + 1 }
        .map { repeat.addTo(date, it) }
        .takeWhile { it <= to }
        .toList()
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

/** The next date of a repeating task that counts from the day it was last handled. */
private fun Entry.nextFromCompletion(
    repeat: Repeat,
    counting: List<Record>,
    taken: Set<LocalDate>,
): LocalDate {
    val last = counting.maxOfOrNull { it.actedDate }
    val start = if (last == null) date else repeat.addTo(last, 1)
    // Each handled date can move the next one on by a day at most.
    return (0L..taken.size.toLong()).map(start::plusDays).first { it !in taken }
}

/**
 * The first date of a fixed series after both the last handled occurrence and the day it was
 * handled.
 */
private fun Entry.nextFixed(
    repeat: Repeat,
    counting: List<Record>,
    taken: Set<LocalDate>,
): LocalDate {
    val handled = counting.maxOfOrNull { maxOf(it.dueDate, it.actedDate) }
    val from = if (handled == null) date else handled.plusDays(1)
    val first = repeat.firstIndexOnOrAfter(date, from)
    return (first..first + taken.size).map { repeat.addTo(date, it) }.first { it !in taken }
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
    val repeat = entry.repeat
    return when {
        repeat == null -> {
            entry.date.takeIf { counting.isEmpty() && it !in taken }
        }

        entry.rule == NextDateRule.FROM_COMPLETION -> {
            entry
                .nextFromCompletion(repeat, counting, taken)
        }

        else -> {
            entry.nextFixed(repeat, counting, taken)
        }
    }
}

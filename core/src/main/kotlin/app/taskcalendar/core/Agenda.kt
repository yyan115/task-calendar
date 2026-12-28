@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class)

package app.taskcalendar.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.LocalTime

@Serializable
enum class ItemState {
    /** An occurrence of an event. */
    EVENT,

    /** The pending occurrence of a task, today or later. */
    DUE,

    /** The pending occurrence of a task, before today. */
    OVERDUE,

    /** A later occurrence of a task, shown for planning. */
    PLANNED,
    DONE,
    SKIPPED,
}

/** One line in the calendar or the due list. */
@Serializable
data class AgendaItem(
    val entryId: String,
    val title: String,
    val type: EntryType,
    val date: LocalDate,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val state: ItemState,
    val actedDate: LocalDate? = null,
    val remark: String = "",
    val repeat: Repeat? = null,
)

@Serializable
data class DueList(
    val overdue: List<AgendaItem>,
    val today: List<AgendaItem>,
    val upcoming: List<AgendaItem>,
)

private val itemOrder =
    compareBy<AgendaItem> { it.date }
        .thenBy { it.startTime }
        .thenBy { it.title.lowercase() }

private fun Entry.item(
    date: LocalDate,
    state: ItemState,
    record: Record? = null,
) = AgendaItem(
    entryId = id,
    title = title,
    type = type,
    date = date,
    startTime = startTime,
    endTime = endTime,
    state = state,
    actedDate = record?.actedDate,
    remark = record?.remark.orEmpty(),
    repeat = repeat,
)

/** Everything shown on the calendar between [from] and [to], both included. */
fun calendarItems(
    entries: List<Entry>,
    records: List<Record>,
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
): List<AgendaItem> {
    val byEntry = records.filter { !it.deleted }.groupBy { it.entryId }
    val items = mutableListOf<AgendaItem>()
    for (entry in entries) {
        if (entry.deleted) continue
        val history = byEntry[entry.id].orEmpty()
        for (record in history) {
            if (record.dueDate in from..to) {
                val state = if (record.action == Action.DONE) ItemState.DONE else ItemState.SKIPPED
                items += entry.item(record.dueDate, state, record)
            }
        }
        if (entry.type == EntryType.EVENT) {
            entry.seriesBetween(maxOf(from, entry.date), to).forEach {
                items += entry.item(it, ItemState.EVENT)
            }
            continue
        }
        val pending = pendingDue(entry, history) ?: continue
        if (pending in from..to) {
            items += entry.item(pending, if (pending < today) ItemState.OVERDUE else ItemState.DUE)
        }
        val repeat = entry.repeat ?: continue
        val after = maxOf(pending, today)
        val planned =
            if (entry.rule == NextDateRule.FIXED) {
                entry.seriesBetween(maxOf(from, after.plusDays(1)), to)
            } else {
                generateSequence(1L) { it + 1 }
                    .map { repeat.addTo(after, it) }
                    .takeWhile { it <= to }
                    .filter { it >= from }
                    .toList()
            }
        val taken = history.mapTo(HashSet()) { it.dueDate }
        planned.filter { it !in taken }.forEach { items += entry.item(it, ItemState.PLANNED) }
    }
    return items.sortedWith(itemOrder)
}

/** The next occurrence of every active entry, grouped by urgency. */
fun dueList(
    entries: List<Entry>,
    records: List<Record>,
    today: LocalDate,
): DueList {
    val byEntry = records.filter { !it.deleted }.groupBy { it.entryId }
    val items =
        entries
            .filter { !it.deleted }
            .mapNotNull { entry ->
                if (entry.type == EntryType.EVENT) {
                    entry.firstOnOrAfter(today)?.let { entry.item(it, ItemState.EVENT) }
                } else {
                    pendingDue(entry, byEntry[entry.id].orEmpty())?.let {
                        entry.item(it, if (it < today) ItemState.OVERDUE else ItemState.DUE)
                    }
                }
            }.sortedWith(itemOrder)
    return DueList(
        overdue = items.filter { it.date < today },
        today = items.filter { it.date == today },
        upcoming = items.filter { it.date > today },
    )
}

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

/** The days shown, both ends included, and the current day. */
private data class Window(
    val days: ClosedRange<LocalDate>,
    val today: LocalDate,
)

private fun Entry.historyItems(
    history: List<Record>,
    window: Window,
): List<AgendaItem> =
    history.filter { it.dueDate in window.days }.map { record ->
        val state = if (record.action == Action.DONE) ItemState.DONE else ItemState.SKIPPED
        item(record.dueDate, state, record)
    }

private fun Entry.eventItems(window: Window): List<AgendaItem> =
    seriesBetween(maxOf(window.days.start, date), window.days.endInclusive)
        .map { item(it, ItemState.EVENT) }

private fun Entry.pendingState(
    due: LocalDate,
    today: LocalDate,
): ItemState = if (due < today) ItemState.OVERDUE else ItemState.DUE

/** The dates after the pending one that a repeating task will come round on. */
private fun Entry.plannedDates(
    repeat: Repeat,
    after: LocalDate,
    window: Window,
): List<LocalDate> {
    val from = window.days.start
    val to = window.days.endInclusive
    if (rule == NextDateRule.FIXED) return seriesBetween(maxOf(from, after.plusDays(1)), to)
    return generateSequence(1L) { it + 1 }
        .map { repeat.addTo(after, it) }
        .takeWhile { it <= to }
        .filter { it >= from }
        .toList()
}

private fun Entry.taskItems(
    history: List<Record>,
    window: Window,
): List<AgendaItem> {
    val pending = pendingDue(this, history) ?: return emptyList()
    val shown = listOf(pending).filter { it in window.days }
    val current = shown.map { item(it, pendingState(pending, window.today)) }
    val repeat = repeat ?: return current
    val taken = history.mapTo(HashSet()) { it.dueDate }
    val planned = plannedDates(repeat, maxOf(pending, window.today), window)
    return current + planned.filter { it !in taken }.map { item(it, ItemState.PLANNED) }
}

private fun liveHistory(records: List<Record>): Map<String, List<Record>> =
    records.filter { !it.deleted }.groupBy { it.entryId }

/** Everything shown on the calendar between [from] and [to], both included. */
fun calendarItems(
    entries: List<Entry>,
    records: List<Record>,
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
): List<AgendaItem> {
    val byEntry = liveHistory(records)
    val window = Window(from..to, today)
    return entries
        .filter { !it.deleted }
        .flatMap { entry ->
            val history = byEntry[entry.id].orEmpty()
            val ahead =
                if (entry.type == EntryType.EVENT) {
                    entry.eventItems(window)
                } else {
                    entry.taskItems(history, window)
                }
            entry.historyItems(history, window) + ahead
        }.sortedWith(itemOrder)
}

private fun Entry.nextItem(
    history: List<Record>,
    today: LocalDate,
): AgendaItem? {
    if (type == EntryType.EVENT) return firstOnOrAfter(today)?.let { item(it, ItemState.EVENT) }
    return pendingDue(this, history)?.let { item(it, pendingState(it, today)) }
}

/** The next occurrence of every active entry, grouped by urgency. */
fun dueList(
    entries: List<Entry>,
    records: List<Record>,
    today: LocalDate,
): DueList {
    val byEntry = liveHistory(records)
    val items =
        entries
            .filter { !it.deleted }
            .mapNotNull { it.nextItem(byEntry[it.id].orEmpty(), today) }
            .sortedWith(itemOrder)
    return DueList(
        overdue = items.filter { it.date < today },
        today = items.filter { it.date == today },
        upcoming = items.filter { it.date > today },
    )
}

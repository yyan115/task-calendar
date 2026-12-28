package app.taskcalendar.core

import java.time.LocalTime

/** An item without an end time is drawn this long. */
const val DEFAULT_MINUTES = 30

/** The shortest block that is drawn, so a short item can still be read and tapped. */
const val MIN_MINUTES = 20

private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24
const val DAY_MINUTES = HOURS_PER_DAY * MINUTES_PER_HOUR

/** The part of a day that an item takes, in minutes from midnight. */
data class Span(
    val id: String,
    val start: Int,
    val end: Int,
)

/** Where a block goes: [column] of [columns] side by side. */
data class Slot(
    val id: String,
    val column: Int,
    val columns: Int,
)

private fun LocalTime.minutes(): Int = hour * MINUTES_PER_HOUR + minute

/**
 * The span of an item with a start time. A block never ends after midnight or gets shorter than
 * [MIN_MINUTES].
 */
fun spanOf(
    id: String,
    start: LocalTime,
    end: LocalTime?,
): Span {
    val from = start.minutes()
    val to = end?.minutes() ?: (from + DEFAULT_MINUTES)
    val last = minOf(DAY_MINUTES, maxOf(to, from + MIN_MINUTES))
    return Span(id, minOf(from, DAY_MINUTES - MIN_MINUTES), last)
}

/** The longer of two items that start together goes first, so it is the one on the left. */
private val spanOrder = compareBy<Span>({ it.start }, { -it.end }, { it.id })

/** Items that overlap in time, directly or through another item, in the order they start. */
private fun groupsOf(spans: List<Span>): List<List<Span>> {
    val groups = mutableListOf<MutableList<Span>>()
    var groupEnd = 0
    for (span in spans.sortedWith(spanOrder)) {
        if (groups.isEmpty() || span.start >= groupEnd) {
            groups += mutableListOf(span)
            groupEnd = span.end
        } else {
            groups.last() += span
            groupEnd = maxOf(groupEnd, span.end)
        }
    }
    return groups
}

/** The columns of one group, each item in the first column that is free. */
private fun slotsOf(group: List<Span>): List<Slot> {
    val columnEnds = mutableListOf<Int>()
    val columns =
        group.map { span ->
            val free = columnEnds.indexOfFirst { it <= span.start }
            val column = if (free >= 0) free else columnEnds.size
            if (column ==
                columnEnds.size
            ) {
                columnEnds.add(span.end)
            } else {
                columnEnds[column] = span.end
            }
            column
        }
    return group.zip(columns) { span, column -> Slot(span.id, column, columnEnds.size) }
}

/**
 * Puts items that overlap in time side by side. Items that overlap each other, directly or through
 * another item, share the same number of columns, and an item takes the first column that is free.
 */
fun layoutSpans(spans: List<Span>): List<Slot> = groupsOf(spans).flatMap(::slotsOf)

package app.taskcalendar.core

import java.time.LocalTime

/** An item without an end time is drawn this long. */
const val DEFAULT_MINUTES = 30

/** The shortest block that is drawn, so a short item can still be read and tapped. */
const val MIN_MINUTES = 20

const val DAY_MINUTES = 24 * 60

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

/** The span of an item with a start time. A block never ends after midnight or gets shorter than [MIN_MINUTES]. */
fun spanOf(
    id: String,
    start: LocalTime,
    end: LocalTime?,
): Span {
    val from = start.hour * 60 + start.minute
    val to = if (end == null) from + DEFAULT_MINUTES else end.hour * 60 + end.minute
    val last = minOf(DAY_MINUTES, maxOf(to, from + MIN_MINUTES))
    return Span(id, minOf(from, DAY_MINUTES - MIN_MINUTES), last)
}

/**
 * Puts items that overlap in time side by side. Items that overlap each other, directly or through
 * another item, share the same number of columns, and an item takes the first column that is free.
 */
fun layoutSpans(spans: List<Span>): List<Slot> {
    val result = ArrayList<Slot>(spans.size)
    var group = ArrayList<Span>()
    var groupEnd = 0

    fun finish() {
        if (group.isEmpty()) return
        val columnEnds = ArrayList<Int>()
        val columns = IntArray(group.size)
        for (index in group.indices) {
            val span = group[index]
            val free = columnEnds.indexOfFirst { it <= span.start }
            val column = if (free >= 0) free else columnEnds.size
            if (column ==
                columnEnds.size
            ) {
                columnEnds.add(span.end)
            } else {
                columnEnds[column] = span.end
            }
            columns[index] = column
        }
        for (index in group.indices) {
            result
                .add(Slot(group[index].id, columns[index], columnEnds.size))
        }
        group = ArrayList()
    }

    // The longer of two items that start together goes first, so it is the one on the left.
    for (span in spans.sortedWith(compareBy({ it.start }, { -it.end }, { it.id }))) {
        if (span.start >= groupEnd) finish()
        groupEnd = if (group.isEmpty()) span.end else maxOf(groupEnd, span.end)
        group.add(span)
    }
    finish()
    return result
}

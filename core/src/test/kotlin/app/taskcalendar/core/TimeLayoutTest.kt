package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class TimeLayoutTest {
    private fun span(
        id: String,
        start: Int,
        end: Int,
    ) = Span(id, start, end)

    private fun slots(vararg spans: Span) = layoutSpans(spans.toList()).associateBy { it.id }

    private fun at(
        hour: Int,
        minute: Int = 0,
    ) = LocalTime.of(hour, minute)

    @Test
    fun `an item without an end time is half an hour long`() {
        assertEquals(Span("a", 14 * 60 + 30, 15 * 60), spanOf("a", at(14, 30), null))
    }

    @Test
    fun `an item with an end time takes that time`() {
        assertEquals(Span("a", 9 * 60, 11 * 60 + 15), spanOf("a", at(9), at(11, 15)))
    }

    @Test
    fun `a short item is drawn at least as long as the minimum`() {
        assertEquals(Span("a", 600, 600 + MIN_MINUTES), spanOf("a", at(10, 0), at(10, 5)))
        assertEquals(Span("a", 600, 600 + MIN_MINUTES), spanOf("a", at(10, 0), at(10, MIN_MINUTES)))
        assertEquals(
            Span("a", 600, 600 + MIN_MINUTES + 1),
            spanOf("a", at(10, 0), at(10, MIN_MINUTES + 1)),
        )
    }

    @Test
    fun `an item near midnight ends at midnight and keeps its minimum length`() {
        assertEquals(Span("a", 23 * 60 + 40, DAY_MINUTES), spanOf("a", at(23, 40), null))
        assertEquals(
            Span("a", DAY_MINUTES - MIN_MINUTES, DAY_MINUTES),
            spanOf("a", at(23, 59), null),
        )
        assertEquals(
            Span("a", DAY_MINUTES - MIN_MINUTES, DAY_MINUTES),
            spanOf("a", at(23, 45), at(23, 50)),
        )
        assertEquals(Span("a", 23 * 60 + 30, DAY_MINUTES - 5), spanOf("a", at(23, 30), at(23, 55)))
    }

    @Test
    fun `items that do not overlap each have the whole width`() {
        val result = slots(span("a", 0, 60), span("b", 60, 120), span("c", 200, 260))
        assertEquals(Slot("a", 0, 1), result["a"])
        assertEquals(Slot("b", 0, 1), result["b"])
        assertEquals(Slot("c", 0, 1), result["c"])
    }

    @Test
    fun `two items that overlap are side by side`() {
        val result = slots(span("a", 0, 60), span("b", 30, 90))
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
    }

    @Test
    fun `an item that starts when another ends uses the freed column`() {
        val result = slots(span("a", 0, 60), span("b", 30, 90), span("c", 60, 120))
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
        assertEquals(Slot("c", 0, 2), result["c"])
    }

    @Test
    fun `items with the same time get a column each`() {
        val result = slots(span("a", 60, 120), span("b", 60, 120), span("c", 60, 120))
        assertEquals(listOf(0, 1, 2), listOf("a", "b", "c").map { result.getValue(it).column })
        assertEquals(listOf(3, 3, 3), listOf("a", "b", "c").map { result.getValue(it).columns })
    }

    @Test
    fun `a long item keeps its column while shorter ones pass beside it`() {
        val result =
            slots(span("long", 0, 300), span("a", 0, 60), span("b", 60, 120), span("c", 120, 180))
        assertEquals(Slot("long", 0, 2), result["long"])
        assertEquals(1, result.getValue("a").column)
        assertEquals(1, result.getValue("b").column)
        assertEquals(1, result.getValue("c").column)
        assertEquals(2, result.getValue("c").columns)
    }

    @Test
    fun `a group lasts as long as its longest item`() {
        val result = slots(span("long", 0, 300), span("short", 10, 20), span("later", 100, 120))
        assertEquals(Slot("long", 0, 2), result["long"])
        assertEquals(Slot("short", 1, 2), result["short"])
        assertEquals(Slot("later", 1, 2), result["later"])
    }

    @Test
    fun `a new group starts when the earlier one is over`() {
        val result =
            slots(span("a", 0, 60), span("b", 30, 90), span("c", 90, 150), span("d", 100, 120))
        assertEquals(2, result.getValue("a").columns)
        assertEquals(2, result.getValue("c").columns)
        assertEquals(1, result.getValue("d").column)
        assertEquals(0, result.getValue("c").column)
    }

    @Test
    fun `an item that starts when a group of two columns ends has the whole width`() {
        val result = slots(span("a", 0, 60), span("b", 30, 90), span("c", 90, 120))
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
        assertEquals(Slot("c", 0, 1), result["c"])
    }

    @Test
    fun `an item far after a group of two columns has the whole width`() {
        val result = slots(span("a", 0, 60), span("b", 30, 90), span("c", 200, 260))
        assertEquals(Slot("c", 0, 1), result["c"])
    }

    @Test
    fun `items with the same time are ordered by their id whatever the input order`() {
        val result = slots(span("b", 60, 120), span("a", 60, 120))
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
    }

    @Test
    fun `the order of the input does not matter`() {
        val forward = slots(span("a", 0, 60), span("b", 30, 90), span("c", 60, 120))
        val backward = slots(span("c", 60, 120), span("b", 30, 90), span("a", 0, 60))
        assertEquals(forward, backward)
    }

    @Test
    fun `no items give no slots`() {
        assertEquals(emptyList<Slot>(), layoutSpans(emptyList()))
    }

    @Test
    fun `a single item has one column`() {
        assertEquals(listOf(Slot("a", 0, 1)), layoutSpans(listOf(span("a", 10, 40))))
    }
}

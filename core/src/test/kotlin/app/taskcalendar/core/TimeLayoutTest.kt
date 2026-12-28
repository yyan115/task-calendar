package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

private const val SECONDS_PER_MINUTE = 60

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

    /** The minute of the day. */
    private fun minutes(
        hour: Int,
        minute: Int = 0,
    ) = at(hour, minute).toSecondOfDay() / SECONDS_PER_MINUTE

    @Test
    fun `an item without an end time is half an hour long`() {
        assertEquals(
            Span("a", minutes(hour = 14, minute = 30), minutes(hour = 15)),
            spanOf("a", at(hour = 14, minute = 30), null),
        )
    }

    @Test
    fun `an item with an end time takes that time`() {
        assertEquals(
            Span("a", minutes(hour = 9), minutes(hour = 11, minute = 15)),
            spanOf("a", at(hour = 9), at(hour = 11, minute = 15)),
        )
    }

    @Test
    fun `a short item is drawn at least as long as the minimum`() {
        assertEquals(
            Span("a", minutes(hour = 10), minutes(hour = 10) + MIN_MINUTES),
            spanOf("a", at(hour = 10, minute = 0), at(hour = 10, minute = 5)),
        )
        assertEquals(
            Span("a", minutes(hour = 10), minutes(hour = 10) + MIN_MINUTES),
            spanOf("a", at(hour = 10, minute = 0), at(hour = 10, minute = MIN_MINUTES)),
        )
        assertEquals(
            Span("a", minutes(hour = 10), minutes(hour = 10) + MIN_MINUTES + 1),
            spanOf("a", at(hour = 10, minute = 0), at(hour = 10, minute = MIN_MINUTES + 1)),
        )
    }

    @Test
    fun `an item near midnight ends at midnight and keeps its minimum length`() {
        assertEquals(
            Span("a", minutes(hour = 23, minute = 40), DAY_MINUTES),
            spanOf("a", at(hour = 23, minute = 40), null),
        )
        assertEquals(
            Span("a", DAY_MINUTES - MIN_MINUTES, DAY_MINUTES),
            spanOf("a", at(hour = 23, minute = 59), null),
        )
        assertEquals(
            Span("a", DAY_MINUTES - MIN_MINUTES, DAY_MINUTES),
            spanOf("a", at(hour = 23, minute = 45), at(hour = 23, minute = 50)),
        )
        assertEquals(
            Span("a", minutes(hour = 23, minute = 30), minutes(hour = 23, minute = 55)),
            spanOf("a", at(hour = 23, minute = 30), at(hour = 23, minute = 55)),
        )
    }

    @Test
    fun `items that do not overlap each have the whole width`() {
        val result =
            slots(
                span("a", start = 0, end = 60),
                span("b", start = 60, end = 120),
                span("c", start = 200, end = 260),
            )
        assertEquals(Slot("a", 0, 1), result["a"])
        assertEquals(Slot("b", 0, 1), result["b"])
        assertEquals(Slot("c", 0, 1), result["c"])
    }

    @Test
    fun `two items that overlap are side by side`() {
        val result = slots(span("a", start = 0, end = 60), span("b", start = 30, end = 90))
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
    }

    @Test
    fun `an item that starts when another ends uses the freed column`() {
        val result =
            slots(
                span("a", start = 0, end = 60),
                span("b", start = 30, end = 90),
                span("c", start = 60, end = 120),
            )
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
        assertEquals(Slot("c", 0, 2), result["c"])
    }

    @Test
    fun `items with the same time get a column each`() {
        val result =
            slots(
                span("a", start = 60, end = 120),
                span("b", start = 60, end = 120),
                span("c", start = 60, end = 120),
            )
        val ids = listOf("a", "b", "c")
        assertEquals(ids.indices.toList(), ids.map { result.getValue(it).column })
        assertEquals(ids.map { ids.size }, ids.map { result.getValue(it).columns })
    }

    @Test
    fun `a long item keeps its column while shorter ones pass beside it`() {
        val result =
            slots(
                span("long", start = 0, end = 300),
                span("a", start = 0, end = 60),
                span("b", start = 60, end = 120),
                span("c", start = 120, end = 180),
            )
        assertEquals(Slot("long", 0, 2), result["long"])
        assertEquals(1, result.getValue("a").column)
        assertEquals(1, result.getValue("b").column)
        assertEquals(1, result.getValue("c").column)
        assertEquals(2, result.getValue("c").columns)
    }

    @Test
    fun `a group lasts as long as its longest item`() {
        val result =
            slots(
                span("long", start = 0, end = 300),
                span("short", start = 10, end = 20),
                span("later", start = 100, end = 120),
            )
        assertEquals(Slot("long", 0, 2), result["long"])
        assertEquals(Slot("short", 1, 2), result["short"])
        assertEquals(Slot("later", 1, 2), result["later"])
    }

    @Test
    fun `a new group starts when the earlier one is over`() {
        val result =
            slots(
                span("a", start = 0, end = 60),
                span("b", start = 30, end = 90),
                span("c", start = 90, end = 150),
                span("d", start = 100, end = 120),
            )
        assertEquals(2, result.getValue("a").columns)
        assertEquals(2, result.getValue("c").columns)
        assertEquals(1, result.getValue("d").column)
        assertEquals(0, result.getValue("c").column)
    }

    @Test
    fun `an item that starts when a group of two columns ends has the whole width`() {
        val result =
            slots(
                span("a", start = 0, end = 60),
                span("b", start = 30, end = 90),
                span("c", start = 90, end = 120),
            )
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
        assertEquals(Slot("c", 0, 1), result["c"])
    }

    @Test
    fun `an item far after a group of two columns has the whole width`() {
        val result =
            slots(
                span("a", start = 0, end = 60),
                span("b", start = 30, end = 90),
                span("c", start = 200, end = 260),
            )
        assertEquals(Slot("c", 0, 1), result["c"])
    }

    @Test
    fun `items with the same time are ordered by their id whatever the input order`() {
        val result = slots(span("b", start = 60, end = 120), span("a", start = 60, end = 120))
        assertEquals(Slot("a", 0, 2), result["a"])
        assertEquals(Slot("b", 1, 2), result["b"])
    }

    @Test
    fun `the order of the input does not matter`() {
        val forward =
            slots(
                span("a", start = 0, end = 60),
                span("b", start = 30, end = 90),
                span("c", start = 60, end = 120),
            )
        val backward =
            slots(
                span("c", start = 60, end = 120),
                span("b", start = 30, end = 90),
                span("a", start = 0, end = 60),
            )
        assertEquals(forward, backward)
    }

    @Test
    fun `no items give no slots`() {
        assertEquals(emptyList<Slot>(), layoutSpans(emptyList()))
    }

    @Test
    fun `a single item has one column`() {
        assertEquals(listOf(Slot("a", 0, 1)), layoutSpans(listOf(span("a", start = 10, end = 40))))
    }
}

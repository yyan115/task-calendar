package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class NotificationsTest {
    private val setUp = LocalDateTime.parse("2027-01-01T00:00")

    private fun plan(
        entries: List<Entry>,
        now: String,
        records: List<Record> = emptyList(),
        shown: Set<String> = emptySet(),
    ) = planNotifications(entries, records, shown, LocalDateTime.parse(now), setUp, ZoneOffset.UTC)

    @Test
    fun `schedules the next notification`() {
        val plan = plan(listOf(entry("2027-01-02", weekly)), "2027-01-01T09:00")
        assertEquals(emptyList<Alert>(), plan.post)
        assertEquals(LocalDateTime.parse("2027-01-02T12:00"), plan.next)
    }

    @Test
    fun `a task is announced once however long it is missed`() {
        val task = entry("2027-01-02", weekly)
        val first = plan(listOf(task), "2027-01-23T12:00")
        assertEquals(listOf(day("2027-01-02")), first.post.map { it.date })
        assertEquals(null, first.next)
        val again =
            plan(listOf(task), "2027-01-30T12:00", shown = first.post.map { it.key }.toSet())
        assertEquals(emptyList<Alert>(), again.post)
    }

    @Test
    fun `only the latest missed event is announced`() {
        val event = entry("2027-01-02", weekly, type = EntryType.EVENT)
        val plan = plan(listOf(event), "2027-01-23T13:00")
        assertEquals(listOf(day("2027-01-23")), plan.post.map { it.date })
        assertEquals(LocalDateTime.parse("2027-01-30T12:00"), plan.next)
    }

    @Test
    fun `nothing from before the phone was set up is announced`() {
        val birthday = entry("2000-06-01", yearly, type = EntryType.EVENT, created = "2026-01-01")
        assertEquals(emptyList<Alert>(), plan(listOf(birthday), "2027-01-02T12:00").post)
    }

    @Test
    fun `a notification that was still to come is announced after the phone moves past it`() {
        val east = ZoneOffset.ofHours(14)
        for (type in EntryType.entries) {
            // Saved at 00:00 UTC on 2 January for 12:00, which is 14:00 in the eastern zone.
            val saved = entry("2027-01-02", weekly, type = type)
            val before = plan(listOf(saved), "2027-01-02T09:00")
            assertEquals(LocalDateTime.parse("2027-01-02T12:00"), before.next)

            val now = LocalDateTime.parse("2027-01-02T23:00")
            val unexpected =
                planNotifications(listOf(saved), emptyList(), emptySet(), now, setUp, east)
            assertEquals(emptyList<Alert>(), unexpected.post)
            val moved =
                planNotifications(
                    listOf(saved),
                    emptyList(),
                    emptySet(),
                    now,
                    setUp,
                    east,
                    before.ahead,
                )
            assertEquals(listOf(day("2027-01-02")), moved.post.map { it.date })
            val again =
                planNotifications(
                    listOf(saved),
                    emptyList(),
                    moved.post.map { it.key }.toSet(),
                    now,
                    setUp,
                    east,
                    before.ahead,
                )
            assertEquals(emptyList<Alert>(), again.post)
        }
    }

    @Test
    fun `an entry without a notification time is silent`() {
        val plan = plan(listOf(entry("2027-01-02", alert = null)), "2027-01-02T13:00")
        assertEquals(emptyList<Alert>(), plan.post)
        assertEquals(null, plan.next)
    }

    @Test
    fun `a ticked task is no longer current`() {
        val task = entry("2027-01-02", weekly)
        val before = plan(listOf(task), "2027-01-02T12:00")
        val history = tickPending(task, emptyList(), "2027-01-02")
        val after = plan(listOf(task), "2027-01-02T12:01", history, before.current)
        assertEquals(emptyList<Alert>(), after.post)
        assertTrue(before.current.single() !in after.current)
        assertEquals(LocalDateTime.parse("2027-01-09T12:00"), after.next)
    }
}

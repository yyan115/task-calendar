package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Notification times that do not exist, or happen twice, when the clocks change. */
class DaylightSavingTest {
    private val zones =
        listOf("Europe/London", "America/New_York", "Australia/Sydney", "America/Santiago")
            .map(ZoneId::of)

    /** Plans every minute across a clock change and collects what would be shown. */
    private fun shownAcross(
        zone: ZoneId,
        change: java.time.zone.ZoneOffsetTransition,
    ): Int {
        val date = change.dateTimeBefore.toLocalDate()
        // A time inside the hour that is skipped or repeated.
        val time = minOf(change.dateTimeBefore, change.dateTimeAfter).toLocalTime().plusMinutes(30)
        val entry = entry(date.toString(), alert = time, created = date.minusDays(2).toString())
        val setUp = date.minusDays(2).atStartOfDay()
        val shown = mutableSetOf<String>()
        var count = 0
        var instant = change.instant.minusSeconds(3 * 60 * 60)
        while (instant < change.instant.plusSeconds(3 * 60 * 60)) {
            val now = LocalDateTime.ofInstant(instant, zone)
            val plan = planNotifications(listOf(entry), emptyList(), shown, now, setUp, zone)
            count += plan.post.size
            shown += plan.post.map { it.key }
            instant = instant.plusSeconds(60)
        }
        return count
    }

    @Test
    fun `each clock change shows the notification once`() {
        var changes = 0
        for (zone in zones) {
            var change = zone.rules.nextTransition(day("2027-01-01").atStartOfDay(zone).toInstant())
            repeat(4) {
                // Midnight changes would move the entry to another date.
                if (change.dateTimeBefore.toLocalTime() != LocalTime.MIDNIGHT) {
                    assertEquals("$zone $change", 1, shownAcross(zone, change))
                    changes++
                }
                change = zone.rules.nextTransition(change.instant)
            }
        }
        assertEquals(true, changes >= 8)
    }
}

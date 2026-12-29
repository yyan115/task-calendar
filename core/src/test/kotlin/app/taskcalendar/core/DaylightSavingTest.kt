package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertTrue

/** Notification times that do not exist, or happen twice, when the clocks change. */
private val IntoTheChange = Duration.ofMinutes(30)
private val AroundTheChange = Duration.ofHours(3)
private val Step = Duration.ofMinutes(1)
private const val CHANGES_PER_ZONE = 4
private const val FEWEST_CHANGES = 8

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
        val time =
            minOf(change.dateTimeBefore, change.dateTimeAfter).toLocalTime().plus(IntoTheChange)
        val entry =
            entry(date.toString(), created = date.minusDays(2).toString()).copy(alertTime = time)
        val setUp = date.minusDays(2).atStartOfDay()
        val shown = mutableSetOf<String>()
        var count = 0
        val start = change.instant.minus(AroundTheChange)
        val steps = AroundTheChange.multipliedBy(2).dividedBy(Step)
        for (step in 0 until steps) {
            val now = LocalDateTime.ofInstant(start.plus(Step.multipliedBy(step)), zone)
            val moment = PlanningMoment(shown, now, setUp, zone)
            val plan = planNotifications(listOf(entry), emptyList(), moment)
            count += plan.post.size
            shown += plan.post.map { it.key }
        }
        return count
    }

    @Test
    fun `each clock change shows the notification once`() {
        assertTrue(checkedClockChanges() >= FEWEST_CHANGES)
    }

    /** Checks the clock changes of every zone, and returns how many there were. */
    private fun checkedClockChanges(): Int {
        var changes = 0
        for (zone in zones) {
            var change = zone.rules.nextTransition(day("2027-01-01").atStartOfDay(zone).toInstant())
            repeat(CHANGES_PER_ZONE) {
                // Midnight changes would move the entry to another date.
                if (change.dateTimeBefore.toLocalTime() != LocalTime.MIDNIGHT) {
                    assertEquals("$zone $change", 1, shownAcross(zone, change))
                    changes++
                }
                change = zone.rules.nextTransition(change.instant)
            }
        }
        return changes
    }
}

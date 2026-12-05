package app.taskcalendar.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class Alert(
    val entryId: String,
    val title: String,
    val type: EntryType,
    val date: LocalDate,
    val time: LocalTime,
    val startTime: LocalTime?,
) {
    /** Identifies one notification, so it is shown once. */
    val key: String get() = "$entryId|$date|$time"
}

data class NotificationPlan(
    /** Notifications to show now. */
    val post: List<Alert>,
    /** When to plan again, or null when nothing is scheduled. */
    val next: LocalDateTime?,
    /** Keys that are still relevant. A visible notification with another key is out of date. */
    val current: Set<String>,
)

/**
 * Decides which notifications are due. [setUpAt] is when this phone first ran the app:
 * nothing that came due earlier is announced, so a new phone is not flooded.
 */
fun planNotifications(
    entries: List<Entry>,
    records: List<Record>,
    shown: Set<String>,
    now: LocalDateTime,
    setUpAt: LocalDateTime,
    zone: ZoneId,
): NotificationPlan {
    val byEntry = records.filter { !it.deleted }.groupBy { it.entryId }
    val post = mutableListOf<Alert>()
    val upcoming = mutableListOf<LocalDateTime>()
    val current = mutableSetOf<String>()

    for (entry in entries) {
        val time = entry.alertTime ?: continue
        if (entry.deleted) continue
        val scheduled = LocalDateTime.ofInstant(Instant.ofEpochMilli(entry.scheduleFrom), zone)
        val earliest = maxOf(scheduled, setUpAt)

        fun consider(date: LocalDate) {
            val alert = Alert(entry.id, entry.title, entry.type, date, time, entry.startTime)
            current += alert.key
            if (date.atTime(time) >= earliest && alert.key !in shown) post += alert
        }

        if (entry.type == EntryType.TASK) {
            val pending = pendingDue(entry, byEntry[entry.id].orEmpty()) ?: continue
            if (pending.atTime(time) <= now) consider(pending) else upcoming += pending.atTime(time)
        } else {
            val today = now.toLocalDate()
            var latest = entry.lastOnOrBefore(today)
            if (latest != null && latest.atTime(time) > now) latest = entry.lastOnOrBefore(today.minusDays(1))
            if (latest != null) consider(latest)
            var following = entry.firstOnOrAfter(today)
            if (following != null && following.atTime(time) <= now) {
                following = entry.firstOnOrAfter(today.plusDays(1))
            }
            if (following != null) upcoming += following.atTime(time)
        }
    }
    return NotificationPlan(post, upcoming.minOrNull(), current)
}

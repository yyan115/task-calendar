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
    /** Keys of the notifications still to come, to pass back as `expected` at the next plan. */
    val ahead: Set<String>,
)

/** What one plan knows about the phone and the moment. */
private data class Moment(
    val shown: Set<String>,
    val now: LocalDateTime,
    val setUpAt: LocalDateTime,
    val zone: ZoneId,
    val expected: Set<String>,
)

/** What one entry adds to the plan: a notification that may be due and one still to come. */
private data class Occurrences(
    val due: LocalDate?,
    val next: LocalDate?,
)

/** An event notifies on each of its dates: the last one that has passed and the next one. */
private fun Entry.eventOccurrences(
    time: LocalTime,
    now: LocalDateTime,
): Occurrences {
    val today = now.toLocalDate()
    val onOrBefore = lastOnOrBefore(today)
    val latest =
        if (onOrBefore != null && onOrBefore.atTime(time) > now) {
            lastOnOrBefore(today.minusDays(1))
        } else {
            onOrBefore
        }
    val onOrAfter = firstOnOrAfter(today)
    val following =
        if (onOrAfter != null && onOrAfter.atTime(time) <= now) {
            firstOnOrAfter(today.plusDays(1))
        } else {
            onOrAfter
        }
    return Occurrences(latest, following)
}

/** A task notifies for its one pending date. */
private fun Entry.taskOccurrences(
    time: LocalTime,
    now: LocalDateTime,
    history: List<Record>,
): Occurrences {
    val pending = pendingDue(this, history) ?: return Occurrences(null, null)
    return if (pending.atTime(time) <= now) {
        Occurrences(pending, null)
    } else {
        Occurrences(null, pending)
    }
}

/** Whether a notification that has come due is to be shown now. */
private fun Entry.isNew(
    alert: Alert,
    moment: Moment,
): Boolean {
    val scheduled = LocalDateTime.ofInstant(Instant.ofEpochMilli(scheduleFrom), moment.zone)
    val earliest = maxOf(scheduled, moment.setUpAt)
    val wanted = alert.date.atTime(alert.time) >= earliest || alert.key in moment.expected
    return wanted && alert.key !in moment.shown
}

private fun Entry.plan(
    history: List<Record>,
    moment: Moment,
): NotificationPlan? {
    val time = alertTime?.takeIf { !deleted } ?: return null
    val occurrences =
        if (type == EntryType.TASK) {
            taskOccurrences(time, moment.now, history)
        } else {
            eventOccurrences(time, moment.now)
        }

    fun alertOn(date: LocalDate) = Alert(id, title, type, date, time, startTime)

    val due = occurrences.due?.let(::alertOn)
    val next = occurrences.next?.let(::alertOn)
    return NotificationPlan(
        post = listOfNotNull(due?.takeIf { isNew(it, moment) }),
        next = occurrences.next?.atTime(time),
        current = setOfNotNull(due?.key),
        ahead = setOfNotNull(next?.key),
    )
}

/**
 * Decides which notifications are due. [setUpAt] is when this phone first ran the app:
 * nothing that came due earlier is announced, so a new phone is not flooded.
 *
 * [expected] holds the notifications that the previous plan listed as still to come. They are
 * announced even when a clock or time zone change moves them before [setUpAt] or the last change
 * of their entry.
 */
fun planNotifications(
    entries: List<Entry>,
    records: List<Record>,
    shown: Set<String>,
    now: LocalDateTime,
    setUpAt: LocalDateTime,
    zone: ZoneId,
    expected: Set<String> = emptySet(),
): NotificationPlan {
    val byEntry = records.filter { !it.deleted }.groupBy { it.entryId }
    val moment = Moment(shown, now, setUpAt, zone, expected)
    val plans = entries.mapNotNull { it.plan(byEntry[it.id].orEmpty(), moment) }
    return NotificationPlan(
        post = plans.flatMap { it.post },
        next = plans.mapNotNull { it.next }.minOrNull(),
        current = plans.flatMapTo(mutableSetOf()) { it.current },
        ahead = plans.flatMapTo(mutableSetOf()) { it.ahead },
    )
}

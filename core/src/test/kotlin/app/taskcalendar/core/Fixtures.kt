package app.taskcalendar.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

fun day(text: String): LocalDate = LocalDate.parse(text)

fun millis(date: String): Long = day(date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

fun draft(
    date: String,
    repeat: Repeat? = null,
    rule: NextDateRule = NextDateRule.FIXED,
    type: EntryType = EntryType.TASK,
    title: String = "Water plants",
    alert: LocalTime? = LocalTime.NOON,
) = EntryDraft(
    title = title,
    type = type,
    date = day(date),
    repeat = repeat,
    rule = rule,
    alertTime = alert,
)

fun entry(
    date: String,
    repeat: Repeat? = null,
    rule: NextDateRule = NextDateRule.FIXED,
    type: EntryType = EntryType.TASK,
    id: String = "e1",
    title: String = "Water plants",
    alert: LocalTime? = LocalTime.NOON,
    created: String = date,
) = createEntry(id, draft(date, repeat, rule, type, title, alert), millis(created))

val weekly = Repeat(RepeatUnit.WEEK, 1)
val monthly = Repeat(RepeatUnit.MONTH, 1)
val quarterly = Repeat(RepeatUnit.MONTH, 3)
val yearly = Repeat(RepeatUnit.YEAR, 1)

/** Ticks the pending occurrence on [on] and returns the new history. */
fun tickPending(
    entry: Entry,
    records: List<Record>,
    on: String,
    action: Action = Action.DONE,
    remark: String = "",
): List<Record> {
    val due = checkNotNull(pendingDue(entry, records)) { "Nothing is due" }
    val record = recordResult(entry, records, due, action, day(on), remark, millis(on) + 1)
    return records.filter { it.id != record.id } + record
}

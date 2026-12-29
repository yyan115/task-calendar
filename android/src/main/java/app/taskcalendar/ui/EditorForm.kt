package app.taskcalendar.ui

import androidx.compose.runtime.saveable.Saver
import app.taskcalendar.core.AppJson
import app.taskcalendar.core.DEFAULT_ALERT_TIME
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.NextDateRule
import app.taskcalendar.core.Record
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.core.defaultRule
import app.taskcalendar.core.shownDate
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime

/** When a new entry with a time starts, unless it was added at a time of the day. */
private val DefaultStart: LocalTime = LocalTime.of(9, 0)

/** Everything typed into the form, saved so that rotating or reopening keeps it. */
@Serializable
internal data class EditorForm(
    val title: String,
    val type: EntryType,
    val date: String,
    val allDay: Boolean,
    val start: String,
    val end: String?,
    val unit: RepeatUnit?,
    val interval: Int,
    val rule: NextDateRule?,
    val notify: Boolean,
    val alert: String?,
    val notes: String,
) {
    val repeat: Repeat? get() = unit?.let { Repeat(it, interval) }
    val repeatingTask: Boolean get() = type == EntryType.TASK && repeat != null
    val nextDateRule: NextDateRule get() = rule ?: defaultRule(repeat)
    val alertTime: LocalTime
        get() =
            when {
                alert != null -> LocalTime.parse(alert)
                allDay -> DEFAULT_ALERT_TIME
                else -> LocalTime.parse(start)
            }

    fun draft() =
        EntryDraft(
            title = title,
            type = type,
            date = LocalDate.parse(date),
            startTime = LocalTime.parse(start).takeUnless { allDay },
            endTime = end?.takeUnless { allDay }?.let(LocalTime::parse),
            repeat = repeat,
            rule = nextDateRule.takeIf { repeatingTask } ?: NextDateRule.FIXED,
            alertTime = alertTime.takeIf { notify },
            notes = notes,
        )
}

/** Changes the form as it is now. */
internal typealias FormUpdate = (EditorForm.() -> EditorForm) -> Unit

internal val formSaver =
    Saver<EditorForm, String>(
        save = { AppJson.encodeToString(EditorForm.serializer(), it) },
        restore = { AppJson.decodeFromString(EditorForm.serializer(), it) },
    )

/** The form for a new entry. */
private fun emptyForm(
    date: LocalDate,
    time: LocalTime?,
) = EditorForm(
    title = "",
    type = EntryType.TASK,
    date = date.toString(),
    allDay = time == null,
    start = (time ?: DefaultStart).toString(),
    end = null,
    unit = null,
    interval = 1,
    rule = null,
    notify = true,
    alert = null,
    notes = "",
)

private fun formFor(
    entry: Entry,
    records: List<Record>,
) = EditorForm(
    title = entry.title,
    type = entry.type,
    date = shownDate(entry, records).toString(),
    allDay = entry.startTime == null,
    start = (entry.startTime ?: DefaultStart).toString(),
    end = entry.endTime?.toString(),
    unit = entry.repeat?.unit,
    interval = entry.repeat?.interval ?: 1,
    rule = entry.rule.takeIf { entry.repeat != null },
    notify = entry.alertTime != null,
    alert = entry.alertTime?.toString(),
    notes = entry.notes,
)

internal fun formOf(
    entry: Entry?,
    records: List<Record>,
    initialDate: LocalDate,
    initialTime: LocalTime?,
): EditorForm = if (entry == null) emptyForm(initialDate, initialTime) else formFor(entry, records)

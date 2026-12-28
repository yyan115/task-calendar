@file:UseSerializers(LocalDateSerializer::class, LocalTimeSerializer::class)

package app.taskcalendar.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.LocalTime

/** An event only notifies. A task stays due until it is done or skipped, and keeps history. */
@Serializable
enum class EntryType {
    /** Stored as REMINDER, the name used by databases and devices since 0.1.0. */
    @SerialName("REMINDER")
    EVENT,
    TASK,
}

@Serializable
enum class RepeatUnit { DAY, WEEK, MONTH, YEAR }

/** How the next due date of a repeating task is calculated. */
@Serializable
enum class NextDateRule { FIXED, FROM_COMPLETION }

@Serializable
enum class Action { DONE, SKIPPED }

@Serializable
data class Repeat(
    val unit: RepeatUnit,
    val interval: Int = 1,
)

@Serializable
data class Entry(
    val id: String,
    val title: String,
    val type: EntryType,
    /** First date of the series, or the date of a one-off entry. */
    val date: LocalDate,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val repeat: Repeat? = null,
    val rule: NextDateRule = NextDateRule.FIXED,
    /** Notification time on the due date. Null means no notification. */
    val alertTime: LocalTime? = null,
    val notes: String = "",
    /** Moment the schedule was last set. Older history does not affect the next due date. */
    val scheduleFrom: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** What happened to one occurrence of a task. */
@Serializable
data class Record(
    val entryId: String,
    val dueDate: LocalDate,
    val action: Action,
    val actedDate: LocalDate,
    val actedAt: Long,
    val remark: String = "",
    val updatedAt: Long,
    val deleted: Boolean = false,
) {
    /** The same occurrence ticked on two devices has the same id, so it is stored once. */
    val id: String get() = recordId(entryId, dueDate)
}

fun recordId(
    entryId: String,
    dueDate: LocalDate,
): String = "$entryId:$dueDate"

/** The editable fields of an entry. */
@Serializable
data class EntryDraft(
    val title: String,
    val type: EntryType,
    val date: LocalDate,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val repeat: Repeat? = null,
    val rule: NextDateRule = NextDateRule.FIXED,
    val alertTime: LocalTime? = null,
    val notes: String = "",
)

package app.taskcalendar.core

import java.time.LocalTime

const val MAX_TITLE = 200
const val MAX_NOTES = 5000
const val MAX_REMARK = 1000
const val MAX_INTERVAL = 999

val DEFAULT_ALERT_TIME: LocalTime = LocalTime.NOON

private const val DAYS_PER_WEEK = 7
private const val DAYS_PER_MONTH = 30
private const val DAYS_PER_YEAR = 365
private const val FROM_COMPLETION_DAYS = 4 * DAYS_PER_WEEK

/** The years a date may be in. */
private val YEARS = 1900..2200

/** Repeats of four weeks or longer count from the completion date unless changed. */
fun defaultRule(repeat: Repeat?): NextDateRule {
    if (repeat == null) return NextDateRule.FIXED
    val days =
        when (repeat.unit) {
            RepeatUnit.DAY -> 1
            RepeatUnit.WEEK -> DAYS_PER_WEEK
            RepeatUnit.MONTH -> DAYS_PER_MONTH
            RepeatUnit.YEAR -> DAYS_PER_YEAR
        } * repeat.interval
    return if (days >= FROM_COMPLETION_DAYS) NextDateRule.FROM_COMPLETION else NextDateRule.FIXED
}

/** Why a draft cannot be saved. [message] is the English text sent by the server. */
enum class DraftError(
    val message: String,
) {
    TITLE_REQUIRED("Title required"),
    TITLE_TOO_LONG("Title too long"),
    NOTES_TOO_LONG("Notes too long"),
    DATE_OUT_OF_RANGE("Date out of range"),
    INTERVAL_OUT_OF_RANGE("Repeat interval must be 1 to $MAX_INTERVAL"),
    START_TIME_REQUIRED("Start time required"),
    END_NOT_AFTER_START("End time must be after start time"),
}

private fun textProblem(draft: EntryDraft): DraftError? =
    when {
        draft.title.isBlank() -> DraftError.TITLE_REQUIRED
        draft.title.trim().length > MAX_TITLE -> DraftError.TITLE_TOO_LONG
        draft.notes.length > MAX_NOTES -> DraftError.NOTES_TOO_LONG
        else -> null
    }

private fun dateProblem(draft: EntryDraft): DraftError? {
    val interval = draft.repeat?.interval
    return when {
        draft.date.year !in YEARS -> DraftError.DATE_OUT_OF_RANGE
        interval != null && interval !in 1..MAX_INTERVAL -> DraftError.INTERVAL_OUT_OF_RANGE
        else -> null
    }
}

private fun timeProblem(draft: EntryDraft): DraftError? {
    val end = draft.endTime ?: return null
    val start = draft.startTime ?: return DraftError.START_TIME_REQUIRED
    return DraftError.END_NOT_AFTER_START.takeIf { end <= start }
}

/** Returns the first problem, or null when the draft can be saved. */
fun validate(draft: EntryDraft): DraftError? =
    textProblem(draft) ?: dateProblem(draft) ?: timeProblem(draft)

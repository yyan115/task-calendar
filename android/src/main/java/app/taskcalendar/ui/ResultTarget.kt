package app.taskcalendar.ui

import app.taskcalendar.core.Action
import java.time.LocalDate

/** The occurrence a result dialog is for. */
data class ResultTarget(
    val entryId: String,
    val dueDate: LocalDate,
    val action: Action,
) {
    fun encode() = "$entryId|$dueDate|${action.name}"

    companion object {
        fun decode(text: String): ResultTarget {
            val (id, date, action) = text.split('|')
            return ResultTarget(id, LocalDate.parse(date), Action.valueOf(action))
        }
    }
}

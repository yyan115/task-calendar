package app.taskcalendar.ui

import androidx.compose.runtime.Immutable
import app.taskcalendar.core.Record
import java.time.LocalDate

/** The occurrence that the dialog is about, with its item's title and record. */
@Immutable
data class ResultContent(
    val title: String,
    val target: ResultTarget,
    val record: Record?,
    val today: LocalDate,
)

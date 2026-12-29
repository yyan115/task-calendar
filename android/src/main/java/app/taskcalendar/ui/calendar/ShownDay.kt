package app.taskcalendar.ui.calendar

import androidx.compose.runtime.Immutable
import app.taskcalendar.data.CalendarData
import java.time.LocalDate

/** The day of a list, with what the calendar holds. */
@Immutable
data class ShownDay(
    val day: LocalDate,
    val data: CalendarData,
    val today: LocalDate,
)

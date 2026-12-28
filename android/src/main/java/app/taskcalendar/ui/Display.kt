package app.taskcalendar.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.taskcalendar.data.Formats
import app.taskcalendar.data.TimeFormat
import app.taskcalendar.data.WeekStart
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * How dates and times are written right now. A screen that reads these is drawn again when they change,
 * and text outside the screens, such as a notification, reads the same values.
 */
object Display {
    var use24Hours by mutableStateOf(true)
        private set

    var firstDay by mutableStateOf(DayOfWeek.MONDAY)
        private set

    /** Set from the phone's language by [update], which runs when the process starts. */
    var locale: Locale by mutableStateOf(Locale.ROOT)
        private set

    fun update(
        context: Context,
        formats: Formats,
    ) {
        locale = Locale.getDefault()
        use24Hours =
            when (formats.time) {
                TimeFormat.SYSTEM -> DateFormat.is24HourFormat(context)
                TimeFormat.H12 -> false
                TimeFormat.H24 -> true
            }
        firstDay =
            when (formats.weekStart) {
                WeekStart.SYSTEM -> WeekFields.of(locale).firstDayOfWeek
                WeekStart.MONDAY -> DayOfWeek.MONDAY
                WeekStart.SUNDAY -> DayOfWeek.SUNDAY
                WeekStart.SATURDAY -> DayOfWeek.SATURDAY
            }
    }
}

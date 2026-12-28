package app.taskcalendar.ui

import app.taskcalendar.data.CalendarData
import java.time.LocalDate

/** What every screen reads and changes. */
internal class Session(
    val viewModel: AppViewModel,
    val settings: SettingsViewModel,
    val data: CalendarData,
    val today: LocalDate,
    val places: Places,
)

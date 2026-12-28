package app.taskcalendar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.taskcalendar.app
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.CalendarData
import app.taskcalendar.data.CalendarView
import app.taskcalendar.data.Formats
import app.taskcalendar.data.ImportOutcome
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** How long the database is still watched after the last screen stops, as during a rotation. */
private const val SUBSCRIPTION_MILLIS = 5_000L

class AppViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = application.app

    /** Null until the database has been read, so screens do not flash an empty state. */
    val data: StateFlow<CalendarData?> =
        container.repository.data
            .map<CalendarData, CalendarData?> { it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_MILLIS), null)
    val today = container.today
    val server = container.server.page
    val appearance = container.settings.appearance

    fun setAppearance(value: Appearance) = container.settings.setAppearance(value)

    val formats = container.settings.formats

    fun setFormats(value: Formats) = container.settings.setFormats(value)

    /** The view of the calendar that was used last. */
    var calendarView: CalendarView
        get() = container.settings.calendarView
        set(value) {
            container.settings.calendarView = value
        }

    val permissionsShown = container.settings.permissionsShown

    fun markPermissionsShown() = container.settings.markPermissionsShown()

    suspend fun exportBackup() = container.repository.exportBackup()

    suspend fun importBackup(text: String): ImportOutcome = container.repository.importText(text)

    fun create(draft: EntryDraft) {
        viewModelScope.launch { val _ = container.repository.create(draft) }
    }

    fun update(
        id: String,
        draft: EntryDraft,
    ) {
        viewModelScope.launch { val _ = container.repository.update(id, draft) }
    }

    fun delete(id: String) {
        viewModelScope.launch { val _ = container.repository.delete(id) }
    }

    fun record(
        id: String,
        dueDate: LocalDate,
        action: Action,
        actedDate: LocalDate,
        remark: String,
        done: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            done(container.repository.record(id, dueDate, action, actedDate, remark))
        }
    }

    fun undo(
        id: String,
        dueDate: LocalDate,
    ) {
        viewModelScope.launch { val _ = container.repository.undo(id, dueDate) }
    }

    /** Replans notifications and fetches changes made elsewhere. */
    fun refresh() {
        viewModelScope.launch {
            container.scheduler.refresh()
            val _ = container.sync()
        }
    }
}

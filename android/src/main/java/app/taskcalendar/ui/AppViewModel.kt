package app.taskcalendar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.taskcalendar.app
import app.taskcalendar.core.Action
import app.taskcalendar.core.BackupException
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.readBackup
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.CalendarData
import app.taskcalendar.data.CalendarView
import app.taskcalendar.data.Formats
import app.taskcalendar.data.ImportOutcome
import app.taskcalendar.sync.SyncError
import java.time.LocalDate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = application.app

    /** Null until the database has been read, so screens do not flash an empty state. */
    val data: StateFlow<CalendarData?> = container.repository.data
        .map<CalendarData, CalendarData?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val today = container.today
    val sync = container.settings.status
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

    suspend fun importBackup(text: String): ImportOutcome = try {
        val plan = container.repository.importBackup(readBackup(text))
        ImportOutcome.Done(plan.entries.size, plan.records.size)
    } catch (e: BackupException) {
        ImportOutcome.Failed(e.problem)
    }

    fun create(draft: EntryDraft) = launch { container.repository.create(draft) }

    fun update(id: String, draft: EntryDraft) = launch { container.repository.update(id, draft) }

    fun delete(id: String) = launch { container.repository.delete(id) }

    fun record(
        id: String,
        dueDate: LocalDate,
        action: Action,
        actedDate: LocalDate,
        remark: String,
        done: (Boolean) -> Unit = {},
    ) = launch { done(container.repository.record(id, dueDate, action, actedDate, remark)) }

    fun undo(id: String, dueDate: LocalDate) = launch { container.repository.undo(id, dueDate) }

    /** Replans notifications and fetches changes made elsewhere. */
    fun refresh() = launch {
        container.scheduler.refresh()
        container.sync()
    }

    fun signIn(address: String, password: String, onResult: (SyncError?) -> Unit) = launch {
        val error = container.syncClient.signIn(address, password)
        if (error == null) container.sync()
        onResult(error)
    }

    fun signOut() = launch { container.syncClient.signOut() }

    fun syncNow() = launch { container.sync() }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

package app.taskcalendar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.taskcalendar.app
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.data.CalendarData
import app.taskcalendar.sync.SyncResult
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = application.app

    val data = container.repository.data.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarData())
    val today = container.today
    val sync = container.settings.status

    fun create(draft: EntryDraft) = launch { container.repository.create(draft) }

    fun update(id: String, draft: EntryDraft) = launch { container.repository.update(id, draft) }

    fun delete(id: String) = launch { container.repository.delete(id) }

    fun tick(id: String, dueDate: LocalDate, action: Action, actedDate: LocalDate, remark: String) =
        launch { container.repository.tick(id, dueDate, action, actedDate, remark) }

    fun undo(id: String, dueDate: LocalDate) = launch { container.repository.undo(id, dueDate) }

    /** Replans notifications and fetches changes made elsewhere. */
    fun refresh() = launch {
        container.scheduler.refresh()
        container.sync()
    }

    fun signIn(address: String, password: String, onResult: (String?) -> Unit) = launch {
        val error = container.syncClient.signIn(address, password)
        if (error == null) container.sync()
        onResult(error)
    }

    fun signOut() = launch { container.syncClient.signOut() }

    fun syncNow(onResult: (SyncResult) -> Unit = {}) = launch { onResult(container.sync()) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

package app.taskcalendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.data.CalendarData
import app.taskcalendar.data.CalendarView
import app.taskcalendar.data.Repository
import app.taskcalendar.data.Settings
import app.taskcalendar.server.ServerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** How long the database is still watched after the last screen stops, as during a rotation. */
private const val SUBSCRIPTION_MILLIS = 5_000L

/** A tick made from a list, which is announced with an offer to take it back. */
data class Ticked(
    val entryId: String,
    val date: LocalDate,
    val action: Action,
)

/** What the screens take from the rest of the app. */
class AppServices(
    val repository: Repository,
    val settings: Settings,
    /** The current date, which moves on while the app is open. */
    val today: StateFlow<LocalDate>,
    /** The page under Settings for a server, or null in the version without one. */
    val server: ServerSettings?,
    /** Replans notifications and fetches changes made elsewhere. */
    val refresh: suspend () -> Unit,
)

/** The calendar: what is stored and the changes that can be made to it. */
class AppViewModel(
    private val services: AppServices,
) : ViewModel() {
    private val repository = services.repository

    /** Null until the database has been read, so screens do not flash an empty state. */
    val uiState: StateFlow<CalendarData?> =
        repository.data
            .map<CalendarData, CalendarData?> { it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_MILLIS), null)
    val today = services.today

    private val lastTick = MutableStateFlow<Ticked?>(null)

    /** The tick that is still to be announced, or null. */
    val ticked: StateFlow<Ticked?> = lastTick.asStateFlow()

    /** The view of the calendar that was used last. */
    var calendarView: CalendarView
        get() = services.settings.calendarView
        set(value) {
            services.settings.calendarView = value
        }

    fun create(draft: EntryDraft) {
        viewModelScope.launch { val _ = repository.create(draft) }
    }

    fun update(
        id: String,
        draft: EntryDraft,
    ) {
        viewModelScope.launch { val _ = repository.update(id, draft) }
    }

    fun delete(id: String) {
        viewModelScope.launch { val _ = repository.delete(id) }
    }

    /** Settles an occurrence for today, and announces it when it was still due. */
    fun tick(
        id: String,
        dueDate: LocalDate,
        action: Action,
    ) {
        viewModelScope.launch {
            if (repository.record(id, dueDate, action, today.value, "")) {
                lastTick.value = Ticked(id, dueDate, action)
            }
        }
    }

    fun tickAnnounced() {
        lastTick.value = null
    }

    fun record(
        id: String,
        dueDate: LocalDate,
        action: Action,
        actedDate: LocalDate,
        remark: String,
    ) {
        viewModelScope.launch {
            val _ = repository.record(id, dueDate, action, actedDate, remark)
        }
    }

    fun undo(
        id: String,
        dueDate: LocalDate,
    ) {
        viewModelScope.launch { val _ = repository.undo(id, dueDate) }
    }

    fun refresh() {
        viewModelScope.launch { services.refresh() }
    }
}

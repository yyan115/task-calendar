package app.taskcalendar

import android.app.Application
import android.content.Context
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.data.Repository
import app.taskcalendar.data.Settings
import app.taskcalendar.notify.Notifications
import app.taskcalendar.notify.Scheduler
import app.taskcalendar.sync.SyncClient
import app.taskcalendar.sync.SyncResult
import app.taskcalendar.sync.SyncWorker
import app.taskcalendar.ui.Display
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob

/** The objects shared by screens, receivers, the sync worker and the widget. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Current date, refreshed whenever the schedule is replanned. */
    val today = MutableStateFlow(LocalDate.now())

    val database = AppDatabase.open(context)
    val settings = Settings(context)
    val repository: Repository = Repository(database, onChanged = {
        scheduler.refresh()
        if (settings.status.value.signedIn) SyncWorker.requestNow(context)
    })
    val scheduler = Scheduler(context, database, repository, settings, today)
    val syncClient = SyncClient(database, settings)

    /** Exchanges changes with the server, then replans notifications and the widget. */
    suspend fun sync(): SyncResult {
        val result = syncClient.sync()
        if (result == SyncResult.Done) scheduler.refresh()
        return result
    }
}

class TaskCalendarApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Display.update(this, container.settings.formats.value)
        Notifications.createChannel(this)
        container.scope.launch {
            container.settings.status.map { it.signedIn }.distinctUntilChanged().collect { signedIn ->
                SyncWorker.schedulePeriodic(this@TaskCalendarApp, signedIn)
            }
        }
        container.scope.launch { container.scheduler.refresh() }
    }
}

val Context.app: AppContainer get() = (applicationContext as TaskCalendarApp).container

package app.taskcalendar

import android.app.Application
import android.content.Context
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.data.Repository
import app.taskcalendar.data.Settings
import app.taskcalendar.notify.Notifications
import app.taskcalendar.notify.Scheduler
import app.taskcalendar.server.ExchangeResult
import app.taskcalendar.server.ServerFeature
import app.taskcalendar.server.serverFeature
import app.taskcalendar.ui.AppServices
import app.taskcalendar.ui.Display
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The objects shared by screens, receivers, background work and the widget. */
class AppContainer(
    context: Context,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    val scope = CoroutineScope(SupervisorJob() + dispatcher)

    /** Current date, refreshed whenever the schedule is replanned. */
    val today = MutableStateFlow(LocalDate.now())

    val database = AppDatabase.open(context)
    val settings = Settings(context)
    val server: ServerFeature = serverFeature(context, database)
    val repository: Repository =
        Repository(database, onChanged = {
            scheduler.refresh()
            server.changed()
        })
    val scheduler = Scheduler(context, database, repository, settings, today)

    /** What the screens use. */
    fun services() =
        AppServices(repository, settings, today, server.page) {
            scheduler.refresh()
            val _ = sync()
        }

    /** Exchanges changes with the server, then replans notifications and the widget. */
    suspend fun sync(): ExchangeResult {
        val result = server.exchange()
        if (result == ExchangeResult.DONE) scheduler.refresh()
        return result
    }
}

/** Open for the unit tests, which set up background work before the app starts. */
open class TaskCalendarApp : Application() {
    private lateinit var built: AppContainer

    /** The objects of the running app, built when it starts. */
    val container: AppContainer get() = built

    override fun onCreate() {
        super.onCreate()
        built = AppContainer(this)
        Display.update(this, container.settings.formats.value)
        Notifications.createChannel(this)
        container.server.start(container.scope)
        container.scope.launch { container.scheduler.refresh() }
    }
}

val Context.app: AppContainer get() = (applicationContext as TaskCalendarApp).container

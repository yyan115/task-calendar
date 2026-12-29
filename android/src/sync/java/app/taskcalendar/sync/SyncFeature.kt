package app.taskcalendar.sync

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.taskcalendar.R
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.server.ExchangeResult
import app.taskcalendar.server.ServerFeature
import app.taskcalendar.server.ServerSettings
import app.taskcalendar.ui.settings.ServerPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Keeps the phone and the server in step. */
class SyncFeature(
    private val context: Context,
    database: AppDatabase,
) : ServerFeature,
    ServerSettings {
    val settings = SyncSettings(context)
    val client = SyncClient(database, settings)
    var savedPasswords: SavedPasswords = SystemPasswords()

    override val page: ServerSettings = this

    override fun start(scope: CoroutineScope) {
        scope.launch {
            settings.status.map { it.signedIn }.distinctUntilChanged().collect { signedIn ->
                SyncWorker.schedulePeriodic(context, signedIn)
            }
        }
    }

    override fun changed() {
        if (settings.status.value.signedIn) SyncWorker.requestNow(context)
    }

    override suspend fun exchange(): ExchangeResult =
        when (client.sync()) {
            SyncResult.Done -> ExchangeResult.DONE
            SyncResult.NotSignedIn -> ExchangeResult.SKIPPED
            is SyncResult.Failed -> ExchangeResult.FAILED
        }

    override suspend fun signOut() = client.signOut()

    @Composable
    override fun summary(): String {
        val status by settings.status.collectAsStateWithLifecycle()
        return status.serverUrl.takeIf { status.signedIn } ?: stringResource(R.string.not_connected)
    }

    @Composable
    override fun Content(sync: suspend () -> Unit) =
        ServerPage(viewModel { SyncViewModel(this@SyncFeature, sync) })
}

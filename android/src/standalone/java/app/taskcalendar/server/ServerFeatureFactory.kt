package app.taskcalendar.server

import android.content.Context
import androidx.work.WorkManager
import app.taskcalendar.data.AppDatabase
import kotlinx.coroutines.CoroutineScope

/** This version has no server support and no permission to use the network. */
private class NoServer(
    private val context: Context,
) : ServerFeature {
    override val page: ServerSettings? = null

    /**
     * Removes the background sync that the other version leaves behind when this one replaces it.
     */
    override fun start(scope: CoroutineScope) {
        WorkManager.getInstance(context).cancelUniqueWork("sync-periodic")
        WorkManager.getInstance(context).cancelUniqueWork("sync-now")
    }

    override fun changed() = Unit

    override suspend fun exchange(): ExchangeResult = ExchangeResult.SKIPPED

    override suspend fun signOut() = Unit
}

// Both versions of the app take the same arguments, and this one has no server to give them to.
@Suppress("UNUSED_PARAMETER")
fun serverFeature(
    context: Context,
    database: AppDatabase,
): ServerFeature = NoServer(context)

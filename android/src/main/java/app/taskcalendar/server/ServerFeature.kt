package app.taskcalendar.server

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope

enum class ExchangeResult {
    DONE,

    /** There is no server to exchange with. */
    SKIPPED,
    FAILED,
}

/**
 * What this version of the app does with a server. Each version supplies its own implementation.
 */
interface ServerFeature {
    /** The page under Settings, or null when this version cannot use a server. */
    val page: ServerSettings?

    /** Starts background work for as long as the process lives. */
    fun start(scope: CoroutineScope)

    /** Called after a change made on this phone. */
    fun changed()

    /** Exchanges changes with the server. */
    suspend fun exchange(): ExchangeResult

    /** Forgets the server. */
    suspend fun signOut()
}

/** The server entry of Settings. */
interface ServerSettings {
    /** The line under the entry in the list of settings. */
    @Composable
    fun summary(): String

    /** The page. [sync] exchanges changes and then replans notifications. */
    @Composable
    fun Content(sync: suspend () -> Unit)
}

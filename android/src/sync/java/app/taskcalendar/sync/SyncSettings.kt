package app.taskcalendar.sync

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.SecureRandom

private const val SERVER_URL = "serverUrl"
private const val TOKEN = "token"
private const val SERVER_ID = "serverId"
private const val CURSOR = "cursor"
private const val LAST_SYNC = "lastSync"
private const val ERROR = "error"
private const val SEED = "seed"

data class SyncStatus(
    val serverUrl: String = "",
    val signedIn: Boolean = false,
    val lastSync: Long = 0,
    val error: SyncError? = null,
)

/**
 * The server connection of this phone. Kept with the other settings, in app-private storage that is
 * not backed up.
 */
class SyncSettings(
    context: Context,
    name: String = "settings",
) {
    private val preferences =
        context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    private val state = MutableStateFlow(read())
    val status: StateFlow<SyncStatus> = state

    var serverUrl: String
        get() = preferences.getString(SERVER_URL, "").orEmpty()
        set(value) = write { putString(SERVER_URL, value) }

    var token: String?
        get() = preferences.getString(TOKEN, null)
        set(value) = write { putString(TOKEN, value) }

    var serverId: String?
        get() = preferences.getString(SERVER_ID, null)
        set(value) = write { putString(SERVER_ID, value) }

    var cursor: Long
        get() = preferences.getLong(CURSOR, 0)
        set(value) = write { putLong(CURSOR, value) }

    /** A number of this phone's own, which spreads its syncs apart from those of other phones. */
    val seed: Long
        get() =
            if (preferences.contains(SEED)) {
                preferences.getLong(SEED, 0)
            } else {
                SecureRandom().nextLong().also { write { putLong(SEED, it) } }
            }

    fun recordSuccess(time: Long) =
        write {
            putLong(LAST_SYNC, time)
            remove(ERROR)
        }

    fun recordError(error: SyncError) = write { putString(ERROR, error.code) }

    private fun write(change: SharedPreferences.Editor.() -> Unit) {
        preferences.edit(action = change)
        state.value = read()
    }

    private fun read() =
        SyncStatus(
            serverUrl = preferences.getString(SERVER_URL, "").orEmpty(),
            signedIn = preferences.getString(TOKEN, null) != null,
            lastSync = preferences.getLong(LAST_SYNC, 0),
            error = preferences.getString(ERROR, null)?.let(SyncError::fromCode),
        )
}

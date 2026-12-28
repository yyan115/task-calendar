package app.taskcalendar.sync

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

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
        get() = preferences.getString("serverUrl", "").orEmpty()
        set(value) = write { putString("serverUrl", value) }

    var token: String?
        get() = preferences.getString("token", null)
        set(value) = write { putString("token", value) }

    var serverId: String?
        get() = preferences.getString("serverId", null)
        set(value) = write { putString("serverId", value) }

    var cursor: Long
        get() = preferences.getLong("cursor", 0)
        set(value) = write { putLong("cursor", value) }

    fun recordSuccess(time: Long) =
        write {
            putLong("lastSync", time)
            remove("error")
        }

    fun recordError(error: SyncError) = write { putString("error", error.code) }

    private fun write(change: SharedPreferences.Editor.() -> Unit) {
        preferences.edit(action = change)
        state.value = read()
    }

    private fun read() =
        SyncStatus(
            serverUrl = preferences.getString("serverUrl", "").orEmpty(),
            signedIn = preferences.getString("token", null) != null,
            lastSync = preferences.getLong("lastSync", 0),
            error = preferences.getString("error", null)?.let(SyncError::fromCode),
        )
}

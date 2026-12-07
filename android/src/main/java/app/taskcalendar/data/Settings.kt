package app.taskcalendar.data

import android.content.Context
import androidx.core.content.edit
import app.taskcalendar.sync.SyncError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class SyncStatus(
    val serverUrl: String = "",
    val signedIn: Boolean = false,
    val lastSync: Long = 0,
    val error: SyncError? = null,
)

/** Device settings. Kept in app-private storage, which is not backed up. */
class Settings(context: Context, name: String = "settings") {
    private val preferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    /** True when an earlier version of the app already ran here, which has asked for its permissions. */
    private val ranBefore = preferences.contains("setUpAt")

    /** When this phone first ran the app. Nothing that came due earlier is notified. */
    val setUpAt: Long = preferences.getLong("setUpAt", 0).takeIf { it > 0 }
        ?: System.currentTimeMillis().also { preferences.edit { putLong("setUpAt", it) } }

    /** The notifications that the last plan listed as still to come. */
    var expectedAlerts: Set<String>
        get() = preferences.getStringSet("expectedAlerts", null).orEmpty().toSet()
        set(value) = preferences.edit { putStringSet("expectedAlerts", value) }

    private val state = MutableStateFlow(read())
    val status: StateFlow<SyncStatus> = state

    private val asked = MutableStateFlow(preferences.getBoolean("permissionsShown", ranBefore))

    /** Whether the page that asks for permissions has been dealt with. */
    val permissionsShown: StateFlow<Boolean> = asked

    fun markPermissionsShown(shown: Boolean = true) {
        preferences.edit { putBoolean("permissionsShown", shown) }
        asked.value = shown
    }

    private val written = MutableStateFlow(readFormats())
    val formats: StateFlow<Formats> = written

    fun setFormats(value: Formats) {
        preferences.edit {
            putString("timeFormat", value.time.code)
            putString("weekStart", value.weekStart.code)
        }
        written.value = value
    }

    /** The view that the calendar was last left in. */
    var calendarView: CalendarView
        get() = CalendarView.fromCode(preferences.getString("calendarView", null))
        set(value) = preferences.edit { putString("calendarView", value.code) }

    private val look = MutableStateFlow(readAppearance())
    val appearance: StateFlow<Appearance> = look

    fun setAppearance(value: Appearance) {
        preferences.edit {
            putString("themeMode", value.mode.code)
            putString("palette", value.palette.code)
            putBoolean("pureBlack", value.pureBlack)
        }
        look.value = value
    }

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

    fun recordSuccess(time: Long) = write {
        putLong("lastSync", time)
        remove("error")
    }

    fun recordError(error: SyncError) = write { putString("error", error.code) }

    private fun write(change: android.content.SharedPreferences.Editor.() -> Unit) {
        preferences.edit(action = change)
        state.value = read()
    }

    private fun readFormats() = Formats(
        time = TimeFormat.fromCode(preferences.getString("timeFormat", null)),
        weekStart = WeekStart.fromCode(preferences.getString("weekStart", null)),
    )

    private fun readAppearance() = Appearance(
        mode = ThemeMode.fromCode(preferences.getString("themeMode", null)),
        palette = Palette.fromCode(preferences.getString("palette", null)),
        pureBlack = preferences.getBoolean("pureBlack", false),
    )

    private fun read() = SyncStatus(
        serverUrl = preferences.getString("serverUrl", "").orEmpty(),
        signedIn = preferences.getString("token", null) != null,
        lastSync = preferences.getLong("lastSync", 0),
        error = preferences.getString("error", null)?.let(SyncError::fromCode),
    )
}

package app.taskcalendar.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Device settings. Kept in app-private storage, which is not backed up. */
class Settings(
    context: Context,
    name: String = "settings",
) {
    private val preferences =
        context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    /** True when an earlier version of the app already ran here, which has asked for its permissions. */
    private val ranBefore = preferences.contains("setUpAt")

    /** When this phone first ran the app. Nothing that came due earlier is notified. */
    val setUpAt: Long =
        preferences.getLong("setUpAt", 0).takeIf { it > 0 }
            ?: System.currentTimeMillis().also { preferences.edit { putLong("setUpAt", it) } }

    /** The notifications that the last plan listed as still to come. */
    var expectedAlerts: Set<String>
        get() = preferences.getStringSet("expectedAlerts", null).orEmpty().toSet()
        set(value) = preferences.edit { putStringSet("expectedAlerts", value) }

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

    private fun readFormats() =
        Formats(
            time = TimeFormat.fromCode(preferences.getString("timeFormat", null)),
            weekStart = WeekStart.fromCode(preferences.getString("weekStart", null)),
        )

    private fun readAppearance() =
        Appearance(
            mode = ThemeMode.fromCode(preferences.getString("themeMode", null)),
            palette = Palette.fromCode(preferences.getString("palette", null)),
            pureBlack = preferences.getBoolean("pureBlack", false),
        )
}

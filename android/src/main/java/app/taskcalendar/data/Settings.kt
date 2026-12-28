package app.taskcalendar.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val SET_UP_AT = "setUpAt"
private const val EXPECTED_ALERTS = "expectedAlerts"
private const val PERMISSIONS_SHOWN = "permissionsShown"
private const val TIME_FORMAT = "timeFormat"
private const val WEEK_START = "weekStart"
private const val CALENDAR_VIEW = "calendarView"
private const val THEME_MODE = "themeMode"
private const val PALETTE = "palette"
private const val PURE_BLACK = "pureBlack"

/** Device settings. Kept in app-private storage, which is not backed up. */
class Settings(
    context: Context,
    name: String = "settings",
) {
    private val preferences =
        context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    /**
     * True when an earlier version of the app already ran here, which has asked for its
     * permissions.
     */
    private val ranBefore = preferences.contains(SET_UP_AT)

    /** When this phone first ran the app. Nothing that came due earlier is notified. */
    val setUpAt: Long =
        preferences.getLong(SET_UP_AT, 0).takeIf { it > 0 }
            ?: System.currentTimeMillis().also { preferences.edit { putLong(SET_UP_AT, it) } }

    /** The notifications that the last plan listed as still to come. */
    var expectedAlerts: Set<String>
        get() = preferences.getStringSet(EXPECTED_ALERTS, null).orEmpty().toSet()
        set(value) = preferences.edit { putStringSet(EXPECTED_ALERTS, value) }

    private val asked = MutableStateFlow(preferences.getBoolean(PERMISSIONS_SHOWN, ranBefore))

    /** Whether the page that asks for permissions has been dealt with. */
    val permissionsShown: StateFlow<Boolean> = asked

    private val written = MutableStateFlow(readFormats())
    val formats: StateFlow<Formats> = written

    /** The view that the calendar was last left in. */
    var calendarView: CalendarView
        get() = CalendarView.fromCode(preferences.getString(CALENDAR_VIEW, null))
        set(value) = preferences.edit { putString(CALENDAR_VIEW, value.code) }

    private val look = MutableStateFlow(readAppearance())
    val appearance: StateFlow<Appearance> = look

    fun markPermissionsShown(shown: Boolean = true) {
        preferences.edit { putBoolean(PERMISSIONS_SHOWN, shown) }
        asked.value = shown
    }

    fun setFormats(value: Formats) {
        preferences.edit {
            putString(TIME_FORMAT, value.time.code)
            putString(WEEK_START, value.weekStart.code)
        }
        written.value = value
    }

    fun setAppearance(value: Appearance) {
        preferences.edit {
            putString(THEME_MODE, value.mode.code)
            putString(PALETTE, value.palette.code)
            putBoolean(PURE_BLACK, value.pureBlack)
        }
        look.value = value
    }

    private fun readFormats() =
        Formats(
            time = TimeFormat.fromCode(preferences.getString(TIME_FORMAT, null)),
            weekStart = WeekStart.fromCode(preferences.getString(WEEK_START, null)),
        )

    private fun readAppearance() =
        Appearance(
            mode = ThemeMode.fromCode(preferences.getString(THEME_MODE, null)),
            palette = Palette.fromCode(preferences.getString(PALETTE, null)),
            pureBlack = preferences.getBoolean(PURE_BLACK, false),
        )
}

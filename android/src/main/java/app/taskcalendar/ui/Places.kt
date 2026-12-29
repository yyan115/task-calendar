package app.taskcalendar.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import app.taskcalendar.R
import app.taskcalendar.data.CalendarView
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime

internal enum class Tab(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    CALENDAR(R.string.calendar, R.drawable.ic_calendar),
    SCHEDULE(R.string.schedule, R.drawable.ic_schedule),
    SETTINGS(R.string.settings, R.drawable.ic_settings),
}

private const val NEW = "new:"
private const val EDIT = "edit:"
private const val AT = '@'

/** Editor targets: "new:<date>", "new:<date>@<time>" or "edit:<id>". */
internal fun newTarget(
    date: LocalDate,
    time: LocalTime? = null,
) = NEW + date + (time?.let { "$AT$it" }.orEmpty())

internal fun editTarget(id: String) = EDIT + id

/** The entry that a target edits, or null for a new one. */
internal fun editedEntry(target: String): String? =
    target.takeIf { it.startsWith(EDIT) }?.removePrefix(EDIT)

internal fun newDate(target: String): LocalDate =
    LocalDate.parse(target.removePrefix(NEW).substringBefore(AT))

internal fun newTime(target: String): LocalTime? =
    target.substringAfter(AT, "").takeIf { it.isNotEmpty() }?.let(LocalTime::parse)

/** The screens of the app, as they lie on the back stack. The tabs are always at the bottom. */
internal sealed interface Screen : NavKey {
    @Serializable
    data object Tabs : Screen

    @Serializable
    data class Detail(
        val id: String,
    ) : Screen

    @Serializable
    data class Editor(
        val target: String,
    ) : Screen
}

/** The states behind [Places]: the dialog and the tab that are open. */
internal class OpenStates(
    val result: MutableState<String?>,
    val tab: MutableState<Tab>,
)

/** The states behind [Places]: what the calendar tab shows. */
internal class CalendarStates(
    val sheetDay: MutableState<String?>,
    val selected: MutableState<String>,
    val anchor: MutableState<String>,
    val view: MutableState<CalendarView>,
)

/** Where the user is. Every value survives the screen being created again. */
internal class Places(
    val screens: NavBackStack<NavKey>,
    open: OpenStates,
    private val calendar: CalendarStates,
    private val keepView: (CalendarView) -> Unit,
) {
    var result by open.result
    var tab by open.tab

    /** The entry that is shown, which stays under an open editor. */
    var detail: String?
        get() = screens.filterIsInstance<Screen.Detail>().lastOrNull()?.id
        set(value) {
            screens.removeAll { it is Screen.Detail }
            if (value != null) {
                val editorAt = screens.indexOfFirst { it is Screen.Editor }
                screens.add(if (editorAt < 0) screens.size else editorAt, Screen.Detail(value))
            }
        }

    var sheetDay: LocalDate?
        get() = calendar.sheetDay.value?.let(LocalDate::parse)
        set(value) {
            calendar.sheetDay.value = value?.toString()
        }

    var selected: LocalDate
        get() = LocalDate.parse(calendar.selected.value)
        set(value) {
            calendar.selected.value = value.toString()
        }

    var anchor: LocalDate
        get() = LocalDate.parse(calendar.anchor.value)
        set(value) {
            calendar.anchor.value = value.toString()
        }

    var view: CalendarView
        get() = calendar.view.value
        set(value) {
            calendar.view.value = value
            keepView(value)
        }

    /** Opens the editor over whatever is shown. */
    fun edit(target: String) {
        closeEditor()
        screens.add(Screen.Editor(target))
    }

    fun closeEditor() {
        val _ = screens.removeAll { it is Screen.Editor }
    }
}

@Composable
internal fun rememberPlaces(
    today: LocalDate,
    view: CalendarView,
    keepView: (CalendarView) -> Unit,
): Places {
    val screens = rememberNavBackStack(Screen.Tabs)
    val open =
        OpenStates(
            result = rememberSaveable { mutableStateOf(null) },
            tab = rememberSaveable { mutableStateOf(Tab.CALENDAR) },
        )
    val calendar =
        CalendarStates(
            sheetDay = rememberSaveable { mutableStateOf(null) },
            selected = rememberSaveable { mutableStateOf(today.toString()) },
            anchor = rememberSaveable { mutableStateOf(today.toString()) },
            view = rememberSaveable { mutableStateOf(view) },
        )
    return Places(screens, open, calendar, keepView)
}

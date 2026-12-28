package app.taskcalendar.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.taskcalendar.data.CalendarView
import app.taskcalendar.ui.calendar.CalendarActions
import app.taskcalendar.ui.calendar.CalendarScreen
import app.taskcalendar.ui.calendar.CalendarState
import app.taskcalendar.ui.calendar.DayList
import app.taskcalendar.ui.calendar.ShownDay
import app.taskcalendar.ui.components.AddButtonSpace
import app.taskcalendar.ui.settings.SettingsModel
import app.taskcalendar.ui.settings.SettingsScreen
import java.time.LocalDate

private val RailWidth = 600.dp
private val TwoPaneWidth = 840.dp

/** Large text needs a wider screen before the day fits beside the month. */
private const val TEXT_SCALE_ALLOWANCE = 0.3f
private const val MAX_WIDTH_FACTOR = 1.5f

private const val CALENDAR_WEIGHT = 1.7f
private const val DAY_WEIGHT = 1.1f

/** How the tabs are laid out on this screen. */
internal data class HomeLayout(
    val rail: Boolean,
    val twoPane: Boolean,
    /** The day whose sheet is open, or null. */
    val sheetDay: LocalDate?,
    /** The date that the floating add button adds to, or null when there is no button. */
    val addDay: LocalDate?,
)

private fun homeLayout(
    width: Dp,
    fontScale: Float,
    session: Session,
): HomeLayout {
    val places = session.places
    val factor = (fontScale - TEXT_SCALE_ALLOWANCE).coerceIn(1f, MAX_WIDTH_FACTOR)
    val twoPane = places.view == CalendarView.MONTH && width >= TwoPaneWidth * factor
    // On wide screens the list beside the month has the add button.
    val addDay =
        when {
            places.tab == Tab.SCHEDULE -> session.today
            places.tab != Tab.CALENDAR || twoPane -> null
            places.view == CalendarView.MONTH -> session.today
            else -> places.anchor
        }
    return HomeLayout(
        rail = width >= RailWidth,
        twoPane = twoPane,
        sheetDay = places.sheetDay.takeIf { !twoPane && places.tab == Tab.CALENDAR },
        addDay = addDay,
    )
}

/** The tabs. Wide screens get a side rail and show the selected day beside the month. */
@Composable
internal fun Home(
    session: Session,
    actions: ItemActions,
    snackbar: SnackbarHostState,
) {
    val tabs = rememberSaveableStateHolder()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = homeLayout(maxWidth, LocalDensity.current.fontScale, session)
        HomeScaffold(session.places, layout, snackbar) { modifier ->
            tabs.SaveableStateProvider(session.places.tab.name) {
                when (session.places.tab) {
                    Tab.CALENDAR -> {
                        CalendarTab(session, actions, layout.twoPane, modifier)
                    }

                    Tab.SCHEDULE -> {
                        ScheduleScreen(
                            session.data,
                            session.today,
                            actions,
                            modifier = modifier,
                        )
                    }

                    Tab.SETTINGS -> {
                        SettingsTab(session.settings, modifier)
                    }
                }
            }
        }
        layout.sheetDay?.let { DaySheet(session, actions, snackbar, it) }
    }
}

@Composable
private fun CalendarTab(
    session: Session,
    actions: ItemActions,
    twoPane: Boolean,
    modifier: Modifier,
) {
    val places = session.places
    Row(modifier) {
        CalendarScreen(
            CalendarState(
                session.data,
                session.today,
                places.anchor,
                places.selected,
                places.view,
            ),
            CalendarActions(
                onView = { places.view = it },
                onAnchor = { places.anchor = it },
                onDay = {
                    places.selected = it
                    places.sheetDay = it
                },
                onOpen = actions.open,
                onAddAt = { date, time -> places.editor = newTarget(date, time) },
            ),
            addSpace = if (twoPane) 0.dp else AddButtonSpace,
            modifier = Modifier.weight(CALENDAR_WEIGHT).fillMaxHeight(),
        )
        if (twoPane) {
            VerticalDivider()
            DayList(
                ShownDay(places.selected, session.data, session.today),
                actions = actions,
                onAdd = { places.editor = newTarget(places.selected) },
                modifier = Modifier.weight(DAY_WEIGHT).fillMaxHeight().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingsTab(
    viewModel: SettingsViewModel,
    modifier: Modifier,
) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val formats by viewModel.formats.collectAsStateWithLifecycle()
    val model =
        SettingsModel(
            server = viewModel.server,
            appearance = appearance,
            onAppearance = { viewModel.setAppearance(it) },
            formats = formats,
            onFormats = { viewModel.setFormats(it) },
            onExport = { viewModel.exportBackup() },
            onImport = { viewModel.importBackup(it) },
            onSync = { viewModel.sync() },
        )
    SettingsScreen(model, modifier)
}

/** The day tapped in the month, over the calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaySheet(
    session: Session,
    actions: ItemActions,
    snackbar: SnackbarHostState,
    day: LocalDate,
) {
    ModalBottomSheet(onDismissRequest = { session.places.sheetDay = null }) {
        Column(Modifier.navigationBarsPadding().testTag("day-sheet")) {
            DayList(
                ShownDay(day, session.data, session.today),
                actions = actions,
                onAdd = { session.places.editor = newTarget(day) },
                modifier = Modifier.weight(1f, fill = false),
            )
            SnackbarHost(snackbar)
        }
    }
}

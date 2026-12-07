package app.taskcalendar.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemColors
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.taskcalendar.core.Action
import app.taskcalendar.data.CalendarData
import app.taskcalendar.R
import app.taskcalendar.ui.calendar.CalendarScreen
import app.taskcalendar.ui.calendar.DayList
import app.taskcalendar.ui.permissions.FirstRunScreen
import app.taskcalendar.ui.permissions.Permissions
import app.taskcalendar.ui.settings.SettingsScreen
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    CALENDAR(R.string.calendar, R.drawable.ic_calendar),
    AGENDA(R.string.agenda, R.drawable.ic_agenda),
    SETTINGS(R.string.settings, R.drawable.ic_settings),
}

/** Editor targets: "new:<date>" or "edit:<id>". */
private fun newTarget(date: LocalDate) = "new:$date"

private fun editTarget(id: String) = "edit:$id"

@Composable
fun AppRoot(viewModel: AppViewModel, openEntry: MutableStateFlow<String?>) {
    val loaded by viewModel.data.collectAsStateWithLifecycle()
    val sized = systemBarsKnown()
    val context = LocalContext.current
    val asked by viewModel.permissionsShown.collectAsStateWithLifecycle()
    // Nothing to ask for when everything is allowed already.
    val askNow = !asked && !Permissions.all(context)
    LaunchedEffect(asked, askNow) {
        if (!asked && !askNow) viewModel.markPermissionsShown()
    }
    Surface(Modifier.fillMaxSize()) {
        if (askNow) {
            FirstRunScreen(onContinue = { viewModel.markPermissionsShown() })
        } else if (sized) {
            loaded?.let { Screens(viewModel, it, openEntry) }
        }
    }
}

/** How long the screens may wait for the system bar sizes. */
private const val SIZES_WAIT_MILLIS = 500L

/**
 * True once Compose has the sizes of the system bars, which arrive with the first frames. A list that
 * is first measured without them is taller than the screen allows, and loses part of its restored
 * scroll position.
 */
@Composable
private fun systemBarsKnown(): Boolean {
    val bars = WindowInsets.systemBars
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val view = LocalView.current
    var known by remember { mutableStateOf(false) }
    LaunchedEffect(view) {
        // The limit keeps the screens from waiting for ever.
        withTimeoutOrNull(SIZES_WAIT_MILLIS) {
            snapshotFlow {
                listOf(
                    bars.getLeft(density, direction),
                    bars.getTop(density),
                    bars.getRight(density, direction),
                    bars.getBottom(density),
                )
            }.first { sizes ->
                val actual = view.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.systemBars())
                actual != null && sizes == listOf(actual.left, actual.top, actual.right, actual.bottom)
            }
        }
        known = true
    }
    return known
}

/**
 * One screen at a time: the editor, an entry, or the tabs. Each keeps its own saved state, so
 * going back returns to the same month, scroll position and typed text.
 */
@Composable
private fun Screens(viewModel: AppViewModel, data: CalendarData, openEntry: MutableStateFlow<String?>) {
    val today by viewModel.today.collectAsStateWithLifecycle()
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var result by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetDay by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf(today.toString()) }
    var tab by rememberSaveable { mutableStateOf(Tab.CALENDAR) }
    val holder = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val markedDone = stringResource(R.string.marked_done)
    val markedSkipped = stringResource(R.string.marked_skipped)
    val undo = stringResource(R.string.undo)

    val requested by openEntry.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        // An open editor stays, so typed text is not lost. The entry shows when it closes.
        requested?.let {
            detail = it
            sheetDay = null
            openEntry.value = null
        }
    }

    val actions = ItemActions(
        open = { detail = it },
        record = { item, action ->
            viewModel.record(item.entryId, item.date, action, today, "") { saved ->
                if (saved) {
                    scope.launch {
                        val answer = snackbar.showSnackbar(
                            if (action == Action.DONE) markedDone else markedSkipped,
                            actionLabel = undo,
                            duration = SnackbarDuration.Short,
                        )
                        if (answer == SnackbarResult.ActionPerformed) viewModel.undo(item.entryId, item.date)
                    }
                }
            }
        },
        edit = { item, action -> result = ResultTarget(item.entryId, item.date, action).encode() },
    )

    val editing = editor
    val viewed = detail?.let { data.entry(it) }
    LaunchedEffect(detail, viewed == null) {
        if (detail != null && viewed == null) detail = null
    }

    when {
        editing != null -> holder.SaveableStateProvider("editor:$editing") {
            val entry = if (editing.startsWith("edit:")) data.entry(editing.removePrefix("edit:")) else null
            fun close() {
                editor = null
                holder.removeState("editor:$editing")
            }
            if (editing.startsWith("edit:") && entry == null) {
                // The entry was deleted on another device.
                LaunchedEffect(editing) { close() }
            } else {
                EditorScreen(
                    entry = entry,
                    records = entry?.let { data.recordsFor(it.id) }.orEmpty(),
                    initialDate = if (entry == null) LocalDate.parse(editing.removePrefix("new:")) else today,
                    onCancel = ::close,
                    onSave = { draft ->
                        if (entry == null) viewModel.create(draft) else viewModel.update(entry.id, draft)
                        close()
                    },
                )
            }
        }

        viewed != null -> holder.SaveableStateProvider("detail:${viewed.id}") {
            fun close() {
                detail = null
                holder.removeState("detail:${viewed.id}")
            }
            BackHandler { close() }
            DetailScreen(
                entry = viewed,
                records = data.recordsFor(viewed.id),
                today = today,
                onBack = ::close,
                onEdit = { editor = editTarget(viewed.id) },
                onResult = { result = it.encode() },
                onDelete = {
                    close()
                    viewModel.delete(viewed.id)
                },
            )
        }

        else -> holder.SaveableStateProvider("home") {
            Home(
                viewModel = viewModel,
                data = data,
                today = today,
                tab = tab,
                onTab = { tab = it },
                selected = LocalDate.parse(selected),
                sheetDay = sheetDay?.let(LocalDate::parse),
                onDay = {
                    selected = it.toString()
                    sheetDay = it.toString()
                },
                onCloseSheet = { sheetDay = null },
                onAdd = { editor = newTarget(it) },
                actions = actions,
                snackbar = snackbar,
            )
        }
    }

    result?.let { encoded ->
        val target = ResultTarget.decode(encoded)
        val entry = data.entry(target.entryId)
        if (entry != null) {
            ResultDialog(
                title = entry.title,
                target = target,
                record = data.recordsFor(entry.id).find { it.dueDate == target.dueDate },
                today = today,
                onDismiss = { result = null },
                onSave = { action, actedDate, remark ->
                    viewModel.record(entry.id, target.dueDate, action, actedDate, remark)
                    result = null
                },
                onRemove = {
                    viewModel.undo(entry.id, target.dueDate)
                    result = null
                },
            )
        }
    }
}

/** The tabs. Wide screens get a side rail and show the selected day beside the month. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Home(
    viewModel: AppViewModel,
    data: CalendarData,
    today: LocalDate,
    tab: Tab,
    onTab: (Tab) -> Unit,
    selected: LocalDate,
    sheetDay: LocalDate?,
    onDay: (LocalDate) -> Unit,
    onCloseSheet: () -> Unit,
    onAdd: (LocalDate) -> Unit,
    actions: ItemActions,
    snackbar: SnackbarHostState,
) {
    val tabs = rememberSaveableStateHolder()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 600.dp
        // Large text needs a wider screen before the day fits beside the month.
        val twoPane = maxWidth >= 840.dp * (LocalDensity.current.fontScale - 0.3f).coerceIn(1f, 1.5f)
        val sheetShown = !twoPane && sheetDay != null && tab == Tab.CALENDAR
        // While the sheet is open, messages appear inside it.
        val messages: @Composable () -> Unit = { if (!sheetShown) SnackbarHost(snackbar) }

        val content: @Composable (Modifier) -> Unit = { modifier ->
            tabs.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.CALENDAR -> Row(modifier) {
                        CalendarScreen(
                            data = data,
                            today = today,
                            selected = selected,
                            onDay = onDay,
                            // On wide screens the list beside the month has the add button.
                            onAdd = if (twoPane) null else ({ onAdd(today) }),
                            modifier = Modifier.weight(1.7f).fillMaxHeight(),
                        )
                        if (twoPane) {
                            VerticalDivider()
                            DayList(
                                day = selected,
                                data = data,
                                today = today,
                                actions = actions,
                                onAdd = { onAdd(selected) },
                                modifier = Modifier.weight(1.1f).fillMaxHeight().padding(top = 8.dp),
                            )
                        }
                    }
                    Tab.AGENDA -> AgendaScreen(data, today, actions, onAdd = { onAdd(today) }, modifier = modifier)
                    Tab.SETTINGS -> {
                        val status by viewModel.sync.collectAsStateWithLifecycle()
                        val appearance by viewModel.appearance.collectAsStateWithLifecycle()
                        SettingsScreen(
                            status = status,
                            appearance = appearance,
                            onAppearance = { viewModel.setAppearance(it) },
                            onExport = { viewModel.exportBackup() },
                            onImport = { viewModel.importBackup(it) },
                            onSignIn = { address, password, done -> viewModel.signIn(address, password, done) },
                            onSync = { viewModel.syncNow() },
                            onSignOut = { viewModel.signOut() },
                            modifier = modifier,
                        )
                    }
                }
            }
        }

        if (rail) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(
                    Modifier.testTag("rail"),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Tab.entries.forEach {
                        NavigationRailItem(
                            selected = tab == it,
                            onClick = { onTab(it) },
                            icon = { Icon(painterResource(it.icon), contentDescription = null) },
                            label = { Text(stringResource(it.label)) },
                            colors = tabColors(),
                            modifier = Modifier.testTag("tab-${it.name}"),
                        )
                    }
                }
                Scaffold(snackbarHost = messages) { padding ->
                    content(Modifier.padding(padding).consumeWindowInsets(padding))
                }
            }
        } else {
            Scaffold(
                snackbarHost = messages,
                bottomBar = {
                    NavigationBar(
                        Modifier.testTag("bar"),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                    ) {
                        Tab.entries.forEach {
                            NavigationBarItem(
                                selected = tab == it,
                                onClick = { onTab(it) },
                                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                                label = { Text(stringResource(it.label)) },
                                colors = barColors(),
                                modifier = Modifier.testTag("tab-${it.name}"),
                            )
                        }
                    }
                },
            ) { padding ->
                content(Modifier.padding(padding).consumeWindowInsets(padding))
            }
        }

        if (sheetShown && sheetDay != null) {
            ModalBottomSheet(onDismissRequest = onCloseSheet) {
                Column(Modifier.navigationBarsPadding().testTag("day-sheet")) {
                    DayList(
                        day = sheetDay,
                        data = data,
                        today = today,
                        actions = actions,
                        onAdd = { onAdd(sheetDay) },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    SnackbarHost(snackbar)
                }
            }
        }
    }
}

/** The selected tab sits in a pill of the primary container colour. */
@Composable
private fun barColors(): NavigationBarItemColors {
    val colors = MaterialTheme.colorScheme
    return NavigationBarItemDefaults.colors(
        selectedIconColor = colors.onPrimaryContainer,
        selectedTextColor = colors.onSurface,
        indicatorColor = colors.primaryContainer,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )
}

@Composable
private fun tabColors(): NavigationRailItemColors {
    val colors = MaterialTheme.colorScheme
    return NavigationRailItemDefaults.colors(
        selectedIconColor = colors.onPrimaryContainer,
        selectedTextColor = colors.onSurface,
        indicatorColor = colors.primaryContainer,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )
}

package app.taskcalendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.taskcalendar.R
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow

private enum class Tab(val label: String, val icon: Int) {
    CALENDAR("Calendar", R.drawable.ic_calendar),
    DUE("Due", R.drawable.ic_due),
    SETTINGS("Settings", R.drawable.ic_settings),
}

/** Editor target for a new entry. */
private const val NEW = ""

@Composable
fun AppRoot(viewModel: AppViewModel, openEntry: MutableStateFlow<String?>) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.CALENDAR) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var ticking by rememberSaveable { mutableStateOf<String?>(null) }

    val requested by openEntry.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        requested?.let {
            detail = it
            editor = null
            openEntry.value = null
        }
    }

    val onTick: (TickTarget) -> Unit = { ticking = it.encode() }
    val editing = editor
    val viewing = detail?.let { data.entry(it) }

    when {
        editing != null -> {
            BackHandler { editor = null }
            val entry = if (editing == NEW) null else data.entry(editing)
            if (editing == NEW || entry != null) {
                EditorScreen(
                    entry = entry,
                    records = entry?.let { data.recordsFor(it.id) }.orEmpty(),
                    initialDate = if (tab == Tab.CALENDAR) LocalDate.parse(selected) else today,
                    onCancel = { editor = null },
                    onSave = { draft ->
                        if (entry == null) viewModel.create(draft) else viewModel.update(entry.id, draft)
                        editor = null
                    },
                )
            }
        }

        viewing != null -> {
            BackHandler { detail = null }
            DetailScreen(
                entry = viewing,
                records = data.recordsFor(viewing.id),
                today = today,
                onBack = { detail = null },
                onEdit = { editor = viewing.id },
                onTick = onTick,
                onDelete = {
                    viewModel.delete(viewing.id)
                    detail = null
                },
            )
        }

        else -> Scaffold(
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            modifier = Modifier.testTag("tab-${it.name}"),
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { Icon(painterResource(it.icon), contentDescription = null) },
                            label = { Text(it.label) },
                        )
                    }
                }
            },
            floatingActionButton = {
                if (tab != Tab.SETTINGS) {
                    FloatingActionButton(onClick = { editor = NEW }) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = "New entry")
                    }
                }
            },
        ) { padding ->
            val modifier = Modifier.padding(padding).padding(horizontal = 12.dp)
            when (tab) {
                Tab.CALENDAR -> CalendarScreen(
                    data = data,
                    today = today,
                    selected = LocalDate.parse(selected),
                    onSelect = { selected = it.toString() },
                    onOpen = { detail = it },
                    onTick = onTick,
                    modifier = modifier,
                )
                Tab.DUE -> DueScreen(data, today, onOpen = { detail = it }, onTick = onTick, modifier = modifier)
                Tab.SETTINGS -> SettingsScreen(viewModel, modifier)
            }
        }
    }

    ticking?.let { encoded ->
        val target = TickTarget.decode(encoded)
        val entry = data.entry(target.entryId)
        if (entry != null) {
            TickDialog(
                title = entry.title,
                target = target,
                record = data.recordsFor(entry.id).find { it.dueDate == target.dueDate },
                today = today,
                onDismiss = { ticking = null },
                onSave = { action, actedDate, remark ->
                    viewModel.tick(entry.id, target.dueDate, action, actedDate, remark)
                    ticking = null
                },
                onRemove = {
                    viewModel.undo(entry.id, target.dueDate)
                    ticking = null
                },
            )
        }
    }
}

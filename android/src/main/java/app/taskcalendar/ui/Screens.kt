package app.taskcalendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.taskcalendar.R
import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.data.CalendarData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * One screen at a time: the editor, an entry, or the tabs. Each keeps its own saved state, so
 * going back returns to the same month, scroll position and typed text.
 */
@Composable
internal fun Screens(
    viewModel: AppViewModel,
    data: CalendarData,
    openEntry: MutableStateFlow<String?>,
) {
    val today by viewModel.today.collectAsStateWithLifecycle()
    val places = rememberPlaces(today, viewModel.calendarView) { viewModel.calendarView = it }
    val session = Session(viewModel, data, today, places)
    val holder = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val actions = itemActions(session, snackbar)
    OpenRequested(openEntry, places)
    val viewed = places.detail?.let { data.entry(it) }
    LaunchedEffect(places.detail, viewed == null) {
        if (places.detail != null && viewed == null) places.detail = null
    }

    val editing = places.editor
    when {
        editing != null -> {
            holder.SaveableStateProvider("editor:$editing") {
                EditorRoute(session, editing) {
                    places.editor = null
                    holder.removeState("editor:$editing")
                }
            }
        }

        viewed != null -> {
            holder.SaveableStateProvider("detail:${viewed.id}") {
                DetailRoute(session, viewed) {
                    places.detail = null
                    holder.removeState("detail:${viewed.id}")
                }
            }
        }

        else -> {
            holder.SaveableStateProvider("home") { Home(session, actions, snackbar) }
        }
    }

    ResultRoute(session)
}

/** Shows the entry that a notification or the widget asks for. */
@Composable
private fun OpenRequested(
    openEntry: MutableStateFlow<String?>,
    places: Places,
) {
    val requested by openEntry.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        // An open editor stays, so typed text is not lost. The entry shows when it closes.
        requested?.let {
            places.detail = it
            places.sheetDay = null
            openEntry.value = null
        }
    }
}

/** Ticking from a list, with an offer to take it back. */
@Composable
private fun itemActions(
    session: Session,
    snackbar: SnackbarHostState,
): ItemActions {
    val viewModel = session.viewModel
    val scope = rememberCoroutineScope()
    val markedDone = stringResource(R.string.marked_done)
    val markedSkipped = stringResource(R.string.marked_skipped)
    val undo = stringResource(R.string.undo)
    return ItemActions(
        open = { session.places.detail = it },
        record = { item, action ->
            viewModel.record(item.entryId, item.date, action, session.today, "") { saved ->
                if (saved) {
                    scope.launch {
                        val answer =
                            snackbar.showSnackbar(
                                if (action == Action.DONE) markedDone else markedSkipped,
                                actionLabel = undo,
                                duration = SnackbarDuration.Short,
                            )
                        if (answer == SnackbarResult.ActionPerformed) {
                            viewModel.undo(item.entryId, item.date)
                        }
                    }
                }
            }
        },
        edit = { item, action ->
            session.places.result = ResultTarget(item.entryId, item.date, action).encode()
        },
    )
}

@Composable
private fun EditorRoute(
    session: Session,
    target: String,
    close: () -> Unit,
) {
    val editedId = editedEntry(target)
    val entry = editedId?.let { session.data.entry(it) }
    if (editedId != null && entry == null) {
        // The entry was deleted on another device.
        LaunchedEffect(target) { close() }
        return
    }
    EditorScreen(
        entry = entry,
        records = entry?.let { session.data.recordsFor(it.id) }.orEmpty(),
        initialDate = if (entry == null) newDate(target) else session.today,
        initialTime = if (entry == null) newTime(target) else null,
        onCancel = close,
        onSave = { draft ->
            if (entry == null) {
                session.viewModel.create(draft)
            } else {
                session.viewModel.update(entry.id, draft)
            }
            close()
        },
    )
}

@Composable
private fun DetailRoute(
    session: Session,
    entry: Entry,
    close: () -> Unit,
) {
    BackHandler { close() }
    DetailScreen(
        entry = entry,
        records = session.data.recordsFor(entry.id),
        today = session.today,
        onBack = close,
        onEdit = { session.places.editor = editTarget(entry.id) },
        onResult = { session.places.result = it.encode() },
        onDelete = {
            close()
            session.viewModel.delete(entry.id)
        },
    )
}

/** The dialog for how one occurrence went, over whichever screen asked. */
@Composable
private fun ResultRoute(session: Session) {
    val places = session.places
    val target = places.result?.let(ResultTarget::decode) ?: return
    val entry = session.data.entry(target.entryId) ?: return
    ResultDialog(
        title = entry.title,
        target = target,
        record = session.data.recordsFor(entry.id).find { it.dueDate == target.dueDate },
        today = session.today,
        onDismiss = { places.result = null },
        onSave = { action, actedDate, remark ->
            session.viewModel.record(entry.id, target.dueDate, action, actedDate, remark)
            places.result = null
        },
        onRemove = {
            session.viewModel.undo(entry.id, target.dueDate)
            places.result = null
        },
    )
}

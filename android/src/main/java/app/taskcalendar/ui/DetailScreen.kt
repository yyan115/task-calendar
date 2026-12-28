package app.taskcalendar.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Record
import app.taskcalendar.core.pendingDue
import java.time.LocalDate

private val DetailWidth = 640.dp

private val deleteTask =
    ConfirmText(
        title = R.string.delete_task,
        message = R.string.delete_task_message,
        confirm = R.string.delete,
        dismiss = R.string.cancel,
    )

private val deleteEvent =
    deleteTask.copy(title = R.string.delete_event, message = R.string.delete_event_message)

/** The item that the screen shows, with its history. */
@Immutable
data class DetailContent(
    val entry: Entry,
    val records: List<Record>,
    val today: LocalDate,
)

/** What the person can do on the screen. */
@Immutable
data class DetailActions(
    val onBack: () -> Unit,
    val onEdit: () -> Unit,
    val onResult: (ResultTarget) -> Unit,
    val onDelete: () -> Unit,
)

@Composable
fun DetailScreen(
    content: DetailContent,
    actions: DetailActions,
) {
    val (entry, records, today) = content
    val (onBack, onEdit, onResult, onDelete) = actions
    var confirming by rememberSaveable { mutableStateOf(false) }
    val task = entry.type == EntryType.TASK
    val pending = pendingDue(entry, records)
    val history = records.sortedByDescending { it.dueDate }

    Scaffold(
        topBar = { DetailBar(onBack, onEdit, onDelete = { confirming = true }) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = DetailWidth).fillMaxSize().testTag("detail"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            ) {
                item(key = "header") { DetailHeader(entry, pending, today) }
                if (pending != null) {
                    item(key = "pending") { PendingCard(entry, pending, today, onResult) }
                }
                item(key = "facts") { Facts(entry) }
                if (task) history(entry, history, today, onResult)
            }
        }
    }

    if (confirming) {
        ConfirmDialog(
            if (task) deleteTask else deleteEvent,
            onDismiss = { confirming = false },
            onConfirm = {
                confirming = false
                onDelete()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailBar(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    TopAppBar(
        title = {},
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
        },
        actions = {
            IconButton(onClick = onEdit) {
                Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit))
            }
            IconButton(onClick = onDelete) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
            }
        },
    )
}

private fun LazyListScope.history(
    entry: Entry,
    records: List<Record>,
    today: LocalDate,
    onResult: (ResultTarget) -> Unit,
) {
    item(key = "history") {
        Text(
            stringResource(R.string.history),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 24.dp, bottom = 12.dp).semantics { heading() },
        )
    }
    if (records.isEmpty()) {
        item(key = "no-history") {
            Text(
                stringResource(R.string.no_history),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    itemsIndexed(records, key = { _, record -> record.id }) { index, record ->
        HistoryRow(record, today, last = index == records.lastIndex) {
            onResult(ResultTarget(entry.id, record.dueDate, record.action))
        }
    }
}

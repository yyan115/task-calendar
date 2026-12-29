package app.taskcalendar.ui.settings

import android.content.res.Resources
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.core.BackupProblem
import app.taskcalendar.data.Documents
import app.taskcalendar.data.ExportedFile
import app.taskcalendar.data.ImportOutcome
import app.taskcalendar.ui.components.NavigationRow
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup
import app.taskcalendar.ui.components.RowText
import kotlinx.coroutines.launch
import java.time.LocalDate

@StringRes
private fun problemText(problem: BackupProblem): Int =
    when (problem) {
        BackupProblem.NOT_AN_EXPORT -> R.string.import_not_export
        BackupProblem.NEWER_VERSION -> R.string.import_newer
        BackupProblem.INVALID -> R.string.import_invalid
    }

private fun Resources.entryCount(count: Int) =
    getQuantityString(R.plurals.entry_count, count, count)

private fun Resources.importResult(outcome: ImportOutcome): String =
    when (outcome) {
        is ImportOutcome.Failed -> getString(problemText(outcome.problem))
        is ImportOutcome.Done -> imported(outcome)
    }

private fun Resources.imported(outcome: ImportOutcome.Done): String {
    if (outcome.entries == 0 && outcome.records == 0) return getString(R.string.import_nothing)
    val history = getQuantityString(R.plurals.history_count, outcome.records, outcome.records)
    return getString(R.string.imported, entryCount(outcome.entries), history)
}

@Composable
private fun rememberDocuments(): Documents {
    val context = LocalContext.current
    return remember(context) { Documents(context.contentResolver) }
}

/** Asks where to save and writes the export there. [report] receives how it went. */
@Composable
private fun rememberExport(
    onExport: suspend () -> ExportedFile,
    report: (String) -> Unit,
): () -> Unit {
    val resources = LocalResources.current
    val documents = rememberDocuments()
    val scope = rememberCoroutineScope()
    val launcher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val _ =
                scope.launch {
                    val file = onExport()
                    report(
                        if (documents.write(uri, file.text)) {
                            resources
                                .getString(R.string.exported, resources.entryCount(file.entries))
                        } else {
                            resources.getString(R.string.import_unreadable)
                        },
                    )
                }
        }
    return { launcher.launch("task-calendar-${LocalDate.now()}.json") }
}

/** Asks for a file and adds what it holds. [report] receives how it went. */
@Composable
private fun rememberImport(
    onImport: suspend (String) -> ImportOutcome,
    report: (String) -> Unit,
): () -> Unit {
    val resources = LocalResources.current
    val documents = rememberDocuments()
    val scope = rememberCoroutineScope()
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val _ =
                scope.launch {
                    val text = documents.read(uri)
                    report(
                        if (text == null) {
                            resources.getString(R.string.import_unreadable)
                        } else {
                            resources.importResult(onImport(text))
                        },
                    )
                }
        }
    return { launcher.launch(arrayOf("*/*")) }
}

@Composable
fun DataPage(
    onExport: suspend () -> ExportedFile,
    onImport: suspend (String) -> ImportOutcome,
) {
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val export = rememberExport(onExport) { message = it }
    val import = rememberImport(onImport) { message = it }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RowGroup {
            NavigationRow(
                icon = R.drawable.ic_upload,
                text =
                    RowText(
                        stringResource(R.string.export_data),
                        stringResource(R.string.export_text),
                    ),
                trailing = null,
                onClick = export,
                modifier = Modifier.testTag("export"),
            )
            RowDivider()
            NavigationRow(
                icon = R.drawable.ic_download,
                text =
                    RowText(
                        stringResource(R.string.import_data),
                        stringResource(R.string.import_text),
                    ),
                trailing = null,
                onClick = import,
                modifier = Modifier.testTag("import"),
            )
        }
        message?.let { Message(it) }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .padding(horizontal = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("data-message"),
    )
}

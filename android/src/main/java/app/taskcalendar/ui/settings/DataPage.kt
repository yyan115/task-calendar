package app.taskcalendar.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import app.taskcalendar.data.ExportedFile
import app.taskcalendar.data.ImportOutcome
import app.taskcalendar.ui.components.NavigationRow
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate

/** Exports are small. A file much larger than any calendar is not one. */
private const val MAX_IMPORT_BYTES = 20 * 1024 * 1024

private fun readLimited(stream: InputStream): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = stream.read(buffer)
        if (count < 0) return out.toByteArray()
        if (out.size() + count > MAX_IMPORT_BYTES) return null
        out.write(buffer, 0, count)
    }
}

@Composable
fun DataPage(
    onExport: suspend () -> ExportedFile,
    onImport: suspend (String) -> ImportOutcome,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    val export =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val file = onExport()
                    val saved =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openOutputStream(uri, "wt")!!.use {
                                    it.write(file.text.toByteArray())
                                }
                            }.isSuccess
                        }
                    message =
                        if (saved) {
                            resources
                                .getString(
                                    R.string.exported,
                                    resources
                                        .getQuantityString(
                                            R.plurals.entry_count,
                                            file.entries,
                                            file.entries,
                                        ),
                                )
                        } else {
                            resources.getString(R.string.import_unreadable)
                        }
                }
            }
        }
    val import =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val bytes =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openInputStream(uri)?.use(::readLimited)
                            }.getOrNull()
                        }
                    message =
                        if (bytes == null) {
                            resources.getString(R.string.import_unreadable)
                        } else {
                            when (val outcome = onImport(bytes.decodeToString())) {
                                is ImportOutcome.Failed -> {
                                    resources.getString(
                                        when (outcome.problem) {
                                            BackupProblem.NOT_AN_EXPORT -> {
                                                R.string.import_not_export
                                            }

                                            BackupProblem.NEWER_VERSION -> {
                                                R.string.import_newer
                                            }

                                            BackupProblem.INVALID -> {
                                                R.string.import_invalid
                                            }
                                        },
                                    )
                                }

                                is ImportOutcome.Done -> {
                                    if (outcome.entries == 0 && outcome.records == 0) {
                                        resources.getString(R.string.import_nothing)
                                    } else {
                                        resources.getString(
                                            R.string.imported,
                                            resources
                                                .getQuantityString(
                                                    R.plurals.entry_count,
                                                    outcome.entries,
                                                    outcome.entries,
                                                ),
                                            resources
                                                .getQuantityString(
                                                    R.plurals.history_count,
                                                    outcome.records,
                                                    outcome.records,
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                }
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RowGroup {
            NavigationRow(
                icon = R.drawable.ic_upload,
                title = stringResource(R.string.export_data),
                subtitle = stringResource(R.string.export_text),
                trailing = null,
                onClick = { export.launch("task-calendar-${LocalDate.now()}.json") },
                modifier = Modifier.testTag("export"),
            )
            RowDivider()
            NavigationRow(
                icon = R.drawable.ic_download,
                title = stringResource(R.string.import_data),
                subtitle = stringResource(R.string.import_text),
                trailing = null,
                onClick = { import.launch(arrayOf("*/*")) },
                modifier = Modifier.testTag("import"),
            )
        }
        message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .padding(horizontal = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("data-message"),
            )
        }
    }
}

package app.taskcalendar.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.taskcalendar.R
import app.taskcalendar.sync.SyncViewModel
import app.taskcalendar.sync.rememberWithLocalNetwork
import app.taskcalendar.ui.dateTime
import app.taskcalendar.ui.syncErrorText
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServerPage(model: SyncViewModel = viewModel()) {
    val status by model.status.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    var address by rememberSaveable { mutableStateOf(status.serverUrl) }
    val password = rememberTextFieldState()
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    if (status.signedIn) {
        Text(status.serverUrl, style = MaterialTheme.typography.titleMedium)
        val last =
            if (status.lastSync == 0L) {
                stringResource(R.string.never)
            } else {
                dateTime(
                    Instant
                        .ofEpochMilli(status.lastSync)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime(),
                )
            }
        Text(
            stringResource(R.string.last_sync, last),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = rememberWithLocalNetwork(model::syncNow)) {
                Text(stringResource(R.string.sync_now))
            }
            FilledTonalButton(onClick = model::signOut) { Text(stringResource(R.string.sign_out)) }
        }
    } else {
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text(stringResource(R.string.address)) },
            placeholder = { Text(stringResource(R.string.address_example)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth().testTag("address"),
        )
        OutlinedSecureTextField(
            state = password,
            label = { Text(stringResource(R.string.password)) },
            modifier = Modifier.fillMaxWidth().testTag("password"),
        )
        val signIn =
            rememberWithLocalNetwork {
                busy = true
                model.signIn(address, password.text.toString()) { error ->
                    busy = false
                    message = error?.let { syncErrorText(resources, it) }
                    if (error == null) password.clearText()
                }
            }
        Button(enabled = !busy && password.text.isNotEmpty(), onClick = signIn) {
            Text(stringResource(R.string.sign_in))
        }
    }
    val problem =
        message?.takeIf { !status.signedIn } ?: status.error?.let { syncErrorText(resources, it) }
    if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
}

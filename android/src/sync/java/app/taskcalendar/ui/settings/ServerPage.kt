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
import app.taskcalendar.sync.SyncStatus
import app.taskcalendar.sync.SyncViewModel
import app.taskcalendar.sync.rememberWithLocalNetwork
import app.taskcalendar.ui.dateTime
import app.taskcalendar.ui.syncErrorText
import java.time.Instant
import java.time.ZoneId

@Composable
fun ServerPage(model: SyncViewModel = viewModel()) {
    val status by model.status.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    if (status.signedIn) {
        SignedIn(status, model)
    } else {
        SignInForm(model, status.serverUrl) { message = it }
    }
    val problem =
        message?.takeIf { !status.signedIn } ?: status.error?.let { syncErrorText(resources, it) }
    if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
}

/** The server that the phone is signed in to, and when it was last reached. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SignedIn(
    status: SyncStatus,
    model: SyncViewModel,
) {
    Text(status.serverUrl, style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.last_sync, lastSync(status.lastSync)),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = rememberWithLocalNetwork(model::syncNow)) {
            Text(stringResource(R.string.sync_now))
        }
        FilledTonalButton(onClick = model::signOut) { Text(stringResource(R.string.sign_out)) }
    }
}

@Composable
private fun lastSync(millis: Long): String {
    if (millis == 0L) return stringResource(R.string.never)
    val moment = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return dateTime(moment.toLocalDateTime())
}

@Composable
private fun SignInForm(
    model: SyncViewModel,
    serverUrl: String,
    onProblem: (String?) -> Unit,
) {
    val resources = LocalResources.current
    var address by rememberSaveable { mutableStateOf(serverUrl) }
    val password = rememberTextFieldState()
    var busy by remember { mutableStateOf(false) }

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
                onProblem(error?.let { syncErrorText(resources, it) })
                if (error == null) password.clearText()
            }
        }
    Button(enabled = !busy && password.text.isNotEmpty(), onClick = signIn) {
        Text(stringResource(R.string.sign_in))
    }
}

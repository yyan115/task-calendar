package app.taskcalendar.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.taskcalendar.R
import app.taskcalendar.sync.SyncFeature
import app.taskcalendar.sync.SyncStatus
import app.taskcalendar.sync.SyncViewModel
import app.taskcalendar.sync.rememberWithLocalNetwork
import app.taskcalendar.ui.dateTime
import app.taskcalendar.ui.syncErrorText
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

@Composable
fun ServerPage(
    feature: SyncFeature,
    sync: suspend () -> Unit,
) {
    val model = viewModel { SyncViewModel(feature, sync) }
    val state by model.uiState.collectAsStateWithLifecycle()
    val status = state.status
    val attempt = state.attempt
    val resources = LocalResources.current
    val context = LocalContext.current

    attempt.accepted?.let { accepted ->
        LaunchedEffect(accepted) {
            model.savedPasswords.save(context, accepted)
            model.offeredToPasswordManager()
        }
    }
    if (status.signedIn) {
        SignedIn(status, model)
    } else {
        SignInForm(model, status.serverUrl, attempt.busy)
    }
    val error = attempt.error.takeUnless { status.signedIn } ?: status.error
    error?.let {
        Text(syncErrorText(resources, it), color = MaterialTheme.colorScheme.error)
    }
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
    busy: Boolean,
) {
    var address by rememberSaveable { mutableStateOf(serverUrl) }
    val password = rememberTextFieldState()
    val context = LocalContext.current

    val scope = rememberCoroutineScope()

    OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        label = { Text(stringResource(R.string.address)) },
        placeholder = { Text(stringResource(R.string.address_example)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("address")
                .semantics { contentType = ContentType.Username },
    )
    OutlinedSecureTextField(
        state = password,
        label = { Text(stringResource(R.string.password)) },
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("password")
                .semantics { contentType = ContentType.Password },
    )
    // The form, and the password with it, goes once the phone is signed in.
    val signIn = rememberWithLocalNetwork { model.signIn(address, password.text.toString()) }
    Button(enabled = !busy && password.text.isNotEmpty(), onClick = signIn) {
        Text(stringResource(R.string.sign_in))
    }
    // Asked for, so that no sheet of a password manager covers the form by itself.
    TextButton(
        onClick = {
            scope.launch {
                model.savedPasswords.offer(context)?.let {
                    address = it.address
                    password.setTextAndPlaceCursorAtEnd(it.password)
                }
            }
        },
    ) {
        Text(stringResource(R.string.use_saved_password))
    }
}

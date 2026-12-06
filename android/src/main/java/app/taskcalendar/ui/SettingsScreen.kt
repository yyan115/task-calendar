package app.taskcalendar.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.taskcalendar.BuildConfig
import app.taskcalendar.R
import app.taskcalendar.data.SyncStatus
import app.taskcalendar.notify.Notifications
import app.taskcalendar.sync.SyncError
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val syncTime = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.UK)

@Composable
fun SettingsScreen(
    status: SyncStatus,
    onSignIn: (address: String, password: String, done: (SyncError?) -> Unit) -> Unit,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Notifications.enabled(context)) }
    // The permission may have changed in the system settings.
    LifecycleResumeEffect(Unit) {
        allowed = Notifications.enabled(context)
        onPauseOrDispose { }
    }

    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).testTag("settings"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.settings),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = 8.dp).semantics { heading() },
            )
            Section(stringResource(R.string.server)) {
                Server(status, onSignIn, onSync, onSignOut)
            }
            Section(stringResource(R.string.notifications)) {
                Text(stringResource(if (allowed) R.string.allowed else R.string.blocked))
                FilledTonalButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }) { Text(stringResource(R.string.notification_settings)) }
                FilledTonalButton(onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }) { Text(stringResource(R.string.battery_settings)) }
            }
            Section(stringResource(R.string.about)) {
                Text(stringResource(R.string.version, BuildConfig.VERSION_NAME))
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp).semantics { heading() },
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Server(
    status: SyncStatus,
    onSignIn: (String, String, (SyncError?) -> Unit) -> Unit,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
) {
    val resources = LocalResources.current
    var address by rememberSaveable { mutableStateOf(status.serverUrl) }
    var password by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    if (status.signedIn) {
        Text(status.serverUrl, style = MaterialTheme.typography.titleMedium)
        val last = if (status.lastSync == 0L) {
            stringResource(R.string.never)
        } else {
            Instant.ofEpochMilli(status.lastSync).atZone(ZoneId.systemDefault()).format(syncTime)
        }
        Text(stringResource(R.string.last_sync, last), color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSync) { Text(stringResource(R.string.sync_now)) }
            FilledTonalButton(onClick = onSignOut) { Text(stringResource(R.string.sign_out)) }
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
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().testTag("password"),
        )
        Button(
            enabled = !busy && password.isNotEmpty(),
            onClick = {
                busy = true
                onSignIn(address, password) { error ->
                    busy = false
                    message = error?.let { syncErrorText(resources, it) }
                    if (error == null) password = ""
                }
            },
        ) { Text(stringResource(R.string.sign_in)) }
    }
    val problem = message?.takeIf { !status.signedIn } ?: status.error?.let { syncErrorText(resources, it) }
    if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
}

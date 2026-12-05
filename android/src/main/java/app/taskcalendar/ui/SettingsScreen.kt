package app.taskcalendar.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.taskcalendar.BuildConfig
import app.taskcalendar.notify.Notifications
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val syncTime = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.UK)

@Composable
fun SettingsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val status by viewModel.sync.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var address by rememberSaveable { mutableStateOf(status.serverUrl) }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(Notifications.enabled(context)) }
    // The permission may have changed in the system settings.
    LifecycleResumeEffect(Unit) {
        allowed = Notifications.enabled(context)
        onPauseOrDispose { }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionTitle("Server")
        if (status.signedIn) {
            Text(status.serverUrl)
            val last = if (status.lastSync == 0L) "Never" else
                Instant.ofEpochMilli(status.lastSync).atZone(ZoneId.systemDefault()).format(syncTime)
            Muted("Last sync: $last")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.syncNow() }) { Text("Sync now") }
                OutlinedButton(onClick = { viewModel.signOut() }) { Text("Sign out") }
            }
        } else {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Address") },
                placeholder = { Text("https://calendar.example.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("address"),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("password"),
            )
            Button(
                enabled = !busy && password.isNotEmpty(),
                onClick = {
                    busy = true
                    viewModel.signIn(address, password) {
                        busy = false
                        message = it
                        if (it == null) password = ""
                    }
                },
            ) { Text("Sign in") }
        }
        (message ?: status.error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        SectionTitle("Notifications")
        Muted(if (allowed) "Allowed" else "Blocked")
        OutlinedButton(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        }) { Text("Notification settings") }
        OutlinedButton(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
            )
        }) { Text("Battery settings") }

        SectionTitle("About")
        Muted("Version ${BuildConfig.VERSION_NAME}")
    }
}

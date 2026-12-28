package app.taskcalendar.ui.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.taskcalendar.R
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup

private class State(
    val notifications: Boolean,
    val battery: Boolean,
    val alarms: Boolean,
)

private fun read(context: Context) =
    State(
        Permissions.notifications(context),
        Permissions.battery(context),
        Permissions.alarms(context),
    )

private fun open(
    context: Context,
    intent: Intent,
) {
    try {
        context.startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        // A phone without that settings page leaves the person on this screen.
    }
}

private fun notificationSettings(context: Context) =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

/**
 * One row for each thing that the app needs, with a button that asks for it and a tick when it is
 * allowed. The rows read the system again whenever the screen comes back from the system settings.
 *
 * The battery question is suppressed for lint: the app is not distributed through Google Play, and
 * reminders need the exemption to arrive on time.
 */
@SuppressLint("BatteryLife")
@Composable
fun PermissionsPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(read(context)) }
    LifecycleResumeEffect(Unit) {
        state = read(context)
        onPauseOrDispose { }
    }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            state = read(context)
            // A refused question is not asked again, so the settings page is the way left.
            if (!granted) open(context, notificationSettings(context))
        }

    RowGroup(modifier) {
        PermissionRow(
            icon = R.drawable.ic_bell,
            title = stringResource(R.string.permission_notifications),
            reason = stringResource(R.string.permission_notifications_text),
            allowed = state.notifications,
            onAllow = {
                if (Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    open(context, notificationSettings(context))
                }
            },
            tag = "permission-notifications",
        )
        RowDivider()
        PermissionRow(
            icon = R.drawable.ic_battery,
            title = stringResource(R.string.permission_battery),
            reason = stringResource(R.string.permission_battery_text),
            allowed = state.battery,
            onAllow = {
                open(
                    context,
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        "package:${context.packageName}".toUri(),
                    ),
                )
            },
            tag = "permission-battery",
        )
        if (Permissions.alarmsApply()) {
            RowDivider()
            PermissionRow(
                icon = R.drawable.ic_alarm,
                title = stringResource(R.string.permission_alarms),
                reason = stringResource(R.string.permission_alarms_text),
                allowed = state.alarms,
                onAllow = {
                    open(
                        context,
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            "package:${context.packageName}".toUri(),
                        ),
                    )
                },
                tag = "permission-alarms",
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: Int,
    title: String,
    reason: String,
    allowed: Boolean,
    onAllow: () -> Unit,
    tag: String,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp),
        )
        Column(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                reason,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        if (allowed) {
            Icon(
                painterResource(R.drawable.ic_check_circle),
                contentDescription = stringResource(R.string.allowed),
                tint = colors.primary,
            )
        } else {
            FilledTonalButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
        }
    }
}

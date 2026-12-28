package app.taskcalendar.sync

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

private const val ANDROID_17 = Build.VERSION_CODES.CINNAMON_BUN

private fun allowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < ANDROID_17 ||
        context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) ==
        PackageManager.PERMISSION_GRANTED

/**
 * Android 17 asks before an app reaches a device on the local network, such as a home server.
 * Returns [action] preceded by that question while it has not been allowed. The action runs after
 * either answer, because a server on the internet needs no permission.
 */
@Composable
fun rememberWithLocalNetwork(action: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val current by rememberUpdatedState(action)
    val question =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            current()
        }
    return {
        if (Build.VERSION.SDK_INT >= ANDROID_17 && !allowed(context)) {
            question.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            current()
        }
    }
}

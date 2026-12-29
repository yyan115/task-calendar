package app.taskcalendar.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.taskcalendar.ui.permissions.FirstRunScreen
import app.taskcalendar.ui.permissions.Permissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun AppRoot(
    viewModel: AppViewModel,
    settings: SettingsViewModel,
    openEntry: MutableStateFlow<String?>,
) {
    val loaded by viewModel.uiState.collectAsStateWithLifecycle()
    val sized = systemBarsKnown()
    val context = LocalContext.current
    val preferences by settings.uiState.collectAsStateWithLifecycle()
    val asked = preferences.permissionsShown
    // Nothing to ask for when everything is allowed already.
    val askNow = !asked && !Permissions.all(context)
    LaunchedEffect(asked, askNow) {
        if (!asked && !askNow) settings.markPermissionsShown()
    }
    Surface(Modifier.fillMaxSize()) {
        if (askNow) {
            FirstRunScreen(onContinue = { settings.markPermissionsShown() })
        } else if (sized) {
            loaded?.let { Screens(viewModel, settings, it, openEntry) }
        }
    }
}

/** How long the screens may wait for the system bar sizes. */
private const val SIZES_WAIT_MILLIS = 500L

/**
 * True once Compose has the system bar sizes, which arrive with the first frames. A list that
 * is first measured without them is taller than the screen allows, and loses part of its restored
 * scroll position.
 */
@Composable
private fun systemBarsKnown(): Boolean {
    val bars = WindowInsets.systemBars
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val view = LocalView.current
    var known by remember { mutableStateOf(false) }
    LaunchedEffect(view) {
        // The limit keeps the screens from waiting for ever.
        withTimeoutOrNull(SIZES_WAIT_MILLIS) {
            snapshotFlow {
                listOf(
                    bars.getLeft(density, direction),
                    bars.getTop(density),
                    bars.getRight(density, direction),
                    bars.getBottom(density),
                )
            }.first { sizes ->
                val actual =
                    view.rootWindowInsets
                        ?.getInsets(
                            android.view.WindowInsets.Type
                                .systemBars(),
                        )
                actual != null &&
                    sizes == listOf(actual.left, actual.top, actual.right, actual.bottom)
            }
        }
        known = true
    }
    return known
}

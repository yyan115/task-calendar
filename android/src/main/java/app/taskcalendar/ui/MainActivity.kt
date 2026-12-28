package app.taskcalendar.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.taskcalendar.app
import app.taskcalendar.ui.theme.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels { factory }
    private val settings: SettingsViewModel by viewModels { factory }

    private val factory by lazy {
        val services = applicationContext.app.services()
        viewModelFactory {
            initializer { AppViewModel(services) }
            initializer { SettingsViewModel(services) }
        }
    }

    /** An entry requested by a notification or the widget. */
    private val openEntry = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // With three-button navigation the system would otherwise draw a band behind the buttons.
        window.isNavigationBarContrastEnforced = false
        if (savedInstanceState == null) read(intent)
        setContent {
            val appearance by settings.appearance.collectAsStateWithLifecycle()
            val formats by settings.formats.collectAsStateWithLifecycle()
            LaunchedEffect(formats) { Display.update(applicationContext, formats) }
            LifecycleResumeEffect(Unit) {
                // The phone may have changed between 12 and 24 hours while the app was away.
                Display.update(applicationContext, settings.formats.value)
                viewModel.refresh()
                onPauseOrDispose { }
            }
            AppTheme(appearance) { AppRoot(viewModel, settings, openEntry) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        intent.getStringExtra(EXTRA_ENTRY)?.let { openEntry.value = it }
    }

    companion object {
        const val EXTRA_ENTRY = "entry"
    }
}

package app.taskcalendar.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.taskcalendar.app
import app.taskcalendar.ui.theme.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    /** An entry requested by a notification or the widget. */
    private val openEntry = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // With three-button navigation the system would otherwise draw a band behind the buttons.
        window.isNavigationBarContrastEnforced = false
        if (savedInstanceState == null) read(intent)
        setContent {
            val appearance by applicationContext.app.settings.appearance
                .collectAsState()
            val formats by applicationContext.app.settings.formats
                .collectAsState()
            LaunchedEffect(formats) { Display.update(applicationContext, formats) }
            AppTheme(appearance) { AppRoot(viewModel, openEntry) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    override fun onResume() {
        super.onResume()
        // The phone may have changed between 12 and 24 hours while the app was away.
        Display.update(this, applicationContext.app.settings.formats.value)
        viewModel.refresh()
    }

    private fun read(intent: Intent) {
        intent.getStringExtra(EXTRA_ENTRY)?.let { openEntry.value = it }
    }

    companion object {
        const val EXTRA_ENTRY = "entry"
    }
}

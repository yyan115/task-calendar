package app.taskcalendar.sync

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.taskcalendar.app
import kotlinx.coroutines.launch

/** The actions of the server page. */
class SyncViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = application.app
    private val feature = container.server as SyncFeature

    val status = feature.settings.status

    fun signIn(
        address: String,
        password: String,
        onResult: (SyncError?) -> Unit,
    ) {
        viewModelScope.launch {
            val error = feature.client.signIn(address, password)
            if (error == null) {
                val _ = container.sync()
            }
            onResult(error)
        }
    }

    fun signOut() {
        viewModelScope.launch { feature.signOut() }
    }

    fun syncNow() {
        viewModelScope.launch { val _ = container.sync() }
    }
}

package app.taskcalendar.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How the last attempt to sign in went. */
data class SignInState(
    val busy: Boolean = false,
    val error: SyncError? = null,
    /** What signed in just now, for the screen to offer to the password manager. */
    val accepted: SavedPassword? = null,
)

/** The actions of the server page. */
class SyncViewModel(
    private val feature: SyncFeature,
    private val sync: suspend () -> Unit,
) : ViewModel() {
    val status = feature.settings.status
    val savedPasswords get() = feature.savedPasswords

    private val attempt = MutableStateFlow(SignInState())
    val signInState: StateFlow<SignInState> = attempt.asStateFlow()

    fun signIn(
        address: String,
        password: String,
    ) {
        attempt.value = SignInState(busy = true)
        viewModelScope.launch {
            val error = feature.client.signIn(address, password)
            if (error == null) sync()
            val accepted = SavedPassword(address, password).takeIf { error == null }
            attempt.value = SignInState(error = error, accepted = accepted)
        }
    }

    fun offeredToPasswordManager() {
        attempt.value = attempt.value.copy(accepted = null)
    }

    fun signOut() {
        viewModelScope.launch { feature.signOut() }
    }

    fun syncNow() {
        viewModelScope.launch { sync() }
    }
}

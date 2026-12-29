package app.taskcalendar.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.taskcalendar.ui.SUBSCRIPTION_MILLIS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** How the last attempt to sign in went. */
data class SignInState(
    val busy: Boolean = false,
    val error: SyncError? = null,
    /** What signed in just now, for the screen to offer to the password manager. */
    val accepted: SavedPassword? = null,
)

/** What the server page shows. */
data class ServerUiState(
    val status: SyncStatus,
    val attempt: SignInState,
)

/** The actions of the server page. */
class SyncViewModel(
    private val feature: SyncFeature,
    private val sync: suspend () -> Unit,
) : ViewModel() {
    val savedPasswords get() = feature.savedPasswords

    private val attempt = MutableStateFlow(SignInState())

    val uiState: StateFlow<ServerUiState> =
        combine(feature.settings.status, attempt, ::ServerUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(SUBSCRIPTION_MILLIS),
                ServerUiState(feature.settings.status.value, attempt.value),
            )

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

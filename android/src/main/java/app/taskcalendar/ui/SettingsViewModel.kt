package app.taskcalendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Formats
import app.taskcalendar.data.ImportOutcome
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The settings of the phone, as the screens show them. */
data class SettingsUiState(
    val appearance: Appearance,
    val formats: Formats,
    /** Whether the page that asks for permissions has been dealt with. */
    val permissionsShown: Boolean,
)

/** The settings of the phone, and what the Settings tab does with the stored data. */
class SettingsViewModel(
    private val services: AppServices,
) : ViewModel() {
    private val settings = services.settings

    val server = services.server

    val uiState: StateFlow<SettingsUiState> =
        combine(
            settings.appearance,
            settings.formats,
            settings.permissionsShown,
            ::SettingsUiState,
        ).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(SUBSCRIPTION_MILLIS),
            SettingsUiState(
                settings.appearance.value,
                settings.formats.value,
                settings.permissionsShown.value,
            ),
        )

    fun setAppearance(value: Appearance) = settings.setAppearance(value)

    fun setFormats(value: Formats) = settings.setFormats(value)

    fun markPermissionsShown() = settings.markPermissionsShown()

    suspend fun exportBackup() = services.repository.exportBackup()

    suspend fun importBackup(text: String): ImportOutcome = services.repository.importText(text)

    suspend fun sync() = services.refresh()
}

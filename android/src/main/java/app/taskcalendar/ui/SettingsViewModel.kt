package app.taskcalendar.ui

import androidx.lifecycle.ViewModel
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Formats
import app.taskcalendar.data.ImportOutcome

/** The settings of the phone, and what the Settings tab does with the stored data. */
class SettingsViewModel(
    private val services: AppServices,
) : ViewModel() {
    private val settings = services.settings

    val server = services.server
    val appearance = settings.appearance
    val formats = settings.formats
    val permissionsShown = settings.permissionsShown

    fun setAppearance(value: Appearance) = settings.setAppearance(value)

    fun setFormats(value: Formats) = settings.setFormats(value)

    fun markPermissionsShown() = settings.markPermissionsShown()

    suspend fun exportBackup() = services.repository.exportBackup()

    suspend fun importBackup(text: String): ImportOutcome = services.repository.importText(text)

    suspend fun sync() = services.refresh()
}

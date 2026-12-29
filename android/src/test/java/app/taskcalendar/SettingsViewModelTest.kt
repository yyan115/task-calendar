package app.taskcalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Formats
import app.taskcalendar.data.Palette
import app.taskcalendar.data.TimeFormat
import app.taskcalendar.ui.SettingsUiState
import app.taskcalendar.ui.SettingsViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private const val TIMEOUT_MILLIS = 10_000L

/** The state that the Settings tab shows. */
@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {
    @Before
    fun empty() = reset(onboarded = false)

    private fun model() = SettingsViewModel(container.services())

    private fun SettingsViewModel.stateWhen(held: (SettingsUiState) -> Boolean) =
        runBlocking { withTimeout(TIMEOUT_MILLIS) { uiState.first(held) } }

    @Test
    fun theStateStartsWithWhatIsStored() {
        container.settings.setFormats(Formats(time = TimeFormat.H12))
        assertEquals(
            TimeFormat.H12,
            model()
                .uiState.value.formats.time,
        )
        assertFalse(model().uiState.value.permissionsShown)
    }

    @Test
    fun aChoiceShowsInTheState() {
        val model = model()
        model.setFormats(Formats(time = TimeFormat.H24))
        model.setAppearance(Appearance(palette = Palette.FOREST))
        model.markPermissionsShown()
        val state = model.stateWhen { it.permissionsShown }
        assertEquals(TimeFormat.H24, state.formats.time)
        assertEquals(Palette.FOREST, state.appearance.palette)
    }
}

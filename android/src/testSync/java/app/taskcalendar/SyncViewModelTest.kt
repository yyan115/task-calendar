package app.taskcalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.sync.ServerUiState
import app.taskcalendar.sync.SyncError
import app.taskcalendar.sync.SyncViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private const val TIMEOUT_MILLIS = 10_000L

/** The state that the server page shows. */
@RunWith(AndroidJUnit4::class)
class SyncViewModelTest {
    private var syncs = 0

    @Before
    fun empty() = reset()

    private fun model() = SyncViewModel(syncFeature) { syncs++ }

    private fun SyncViewModel.stateWhen(held: (ServerUiState) -> Boolean) =
        runBlocking { withTimeout(TIMEOUT_MILLIS) { uiState.first(held) } }

    @Test
    fun aSignInSyncsAndOffersThePasswordOnce() {
        val model = model()
        model.signIn(testServerUrl, testServerPassword)
        val signedIn = model.stateWhen { it.attempt.accepted != null }
        assertEquals(testServerPassword, signedIn.attempt.accepted?.password)
        assertEquals(1, syncs)
        model.offeredToPasswordManager()
        assertNull(model.stateWhen { it.attempt.accepted == null }.attempt.accepted)
        model.signOut()
        assertFalse(model.stateWhen { !it.status.signedIn }.status.signedIn)
    }

    @Test
    fun aRefusedSignInSaysWhyAndSyncsNothing() {
        val model = model()
        model.signIn(testServerUrl, "a wrong password")
        val refused = model.stateWhen { it.attempt.error != null }
        assertEquals(SyncError.WrongPassword, refused.attempt.error)
        assertEquals(0, syncs)
    }

    @Test
    fun syncingOnRequestRunsOnce() {
        val model = model()
        model.syncNow()
        val _ = waitFor("the sync") { syncs.takeIf { it > 0 } }
        assertEquals(1, syncs)
    }
}

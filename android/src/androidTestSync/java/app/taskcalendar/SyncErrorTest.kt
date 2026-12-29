package app.taskcalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.sync.SyncError
import app.taskcalendar.sync.SyncSettings
import app.taskcalendar.ui.syncErrorText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

/** Every error can be stored, read back and shown. */
@RunWith(AndroidJUnit4::class)
class SyncErrorTest {
    private val errors =
        listOf(
            SyncError.AddressRequired,
            SyncError.Unreachable,
            SyncError.InvalidAddress,
            SyncError.WrongServer,
            SyncError.InsecureAddress,
            SyncError.WrongPassword,
            SyncError.TooManyAttempts,
            SyncError.Server(502),
            SyncError.InvalidResponse,
            SyncError.Failed,
            SyncError.SignInRequired,
        )

    @Test
    fun errorsSurviveStorage() {
        val settings = SyncSettings(context, "sync-error-test")
        assertAllSurvive(settings)
        context.deleteSharedPreferences("sync-error-test")
    }

    private fun assertAllSurvive(settings: SyncSettings) {
        for (error in errors) {
            settings.recordError(error)
            assertEquals(error, SyncSettings(context, "sync-error-test").status.value.error)
            assertTrue(syncErrorText(context.resources, error).isNotBlank())
        }
    }

    @Test
    fun textStoredByAnEarlierVersionIsIgnored() {
        assertNull(SyncError.fromCode("Server unreachable"))
        assertNull(SyncError.fromCode("SERVER:abc"))
    }
}

package app.taskcalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import app.taskcalendar.core.SyncResponse
import app.taskcalendar.sync.SyncError
import app.taskcalendar.sync.SyncResult
import app.taskcalendar.sync.SyncWorker
import app.taskcalendar.sync.normalizeUrl
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection.HTTP_BAD_REQUEST
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR
import java.net.HttpURLConnection.HTTP_OK
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TOO_MANY = 429
private const val TOKEN = """{"token":"t"}"""

/** How the phone takes what a server can answer, and when it tries again. */
@RunWith(AndroidJUnit4::class)
class SyncClientTest {
    private val client get() = syncFeature.client
    private val settings get() = syncFeature.settings
    private val forgotten =
        Json.encodeToString(
            SyncResponse.serializer(),
            SyncResponse("server", 1, true, emptyList(), emptyList()),
        )

    @Before
    fun empty() = reset()

    private fun signIn(address: String) = runBlocking { client.signIn(address, "test-password") }

    private fun sync() = runBlocking { client.sync() }

    /** Signs in to a server that accepts, and answers every sync with [status] and [body]. */
    private fun answering(
        status: Int,
        body: String,
    ): Answering {
        val server =
            Answering { path -> if (path == "/api/login") HTTP_OK to TOKEN else status to body }
        assertEquals(null, signIn(server.url))
        return server
    }

    private fun signInAnswer(
        status: Int,
        body: String,
    ): SyncError? = Answering { status to body }.use { signIn(it.url) }

    private fun retryWaits(): Boolean =
        WorkManager
            .getInstance(context)
            .getWorkInfosForUniqueWork("sync-now")
            .get()
            .any { it.state == WorkInfo.State.ENQUEUED }

    private fun runWorker() =
        runBlocking { TestListenableWorkerBuilder<SyncWorker>(context).build().doWork() }

    @Test
    fun anAddressWithoutASchemeIsSecured() {
        assertEquals("https://calendar.example", normalizeUrl(" calendar.example/ "))
        assertEquals("http://127.0.0.1", normalizeUrl("http://127.0.0.1"))
        assertEquals("", normalizeUrl("  "))
    }

    @Test
    fun anAddressThatCannotBeUsedIsNamed() {
        assertEquals(SyncError.AddressRequired, signIn(" "))
        assertEquals(SyncError.InsecureAddress, signIn("http://203.0.113.7"))
        assertEquals(SyncError.InvalidAddress, signIn("ftp://127.0.0.1"))
        val closed = Answering { HTTP_OK to TOKEN }
        closed.close()
        assertEquals(SyncError.Unreachable, signIn(closed.url))
    }

    @Test
    fun aRefusedSignInSaysWhy() {
        assertEquals(SyncError.WrongServer, signInAnswer(HTTP_OK, "<html></html>"))
        assertEquals(SyncError.WrongPassword, signInAnswer(HTTP_UNAUTHORIZED, ""))
        assertEquals(SyncError.TooManyAttempts, signInAnswer(TOO_MANY, ""))
        assertEquals(SyncError.Server(HTTP_INTERNAL_ERROR), signInAnswer(HTTP_INTERNAL_ERROR, ""))
    }

    @Test
    fun aPhoneThatIsNotSignedInSendsNothing() {
        assertEquals(SyncResult.NotSignedIn, sync())
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertTrue(!retryWaits())
    }

    @Test
    fun anEndedSessionAsksForASignIn() {
        answering(HTTP_UNAUTHORIZED, "").use { assertEquals(SyncResult.NotSignedIn, sync()) }
        assertEquals(SyncError.SignInRequired, settings.status.value.error)
        assertTrue(!settings.status.value.signedIn)
    }

    @Test
    fun anAnswerThatCannotBeReadFailsTheSync() {
        answering(HTTP_OK, "{}").use {
            assertEquals(SyncResult.Failed(SyncError.InvalidResponse), sync())
        }
    }

    @Test
    fun aServerThatKeepsForgettingThePhoneFailsTheSync() {
        answering(HTTP_OK, forgotten).use {
            assertEquals(SyncResult.Failed(SyncError.Failed), sync())
        }
    }

    @Test
    fun aPassingFaultIsTriedAgainLater() {
        answering(HTTP_INTERNAL_ERROR, "").use {
            assertEquals(ListenableWorker.Result.success(), runWorker())
        }
        assertEquals(SyncError.Server(HTTP_INTERNAL_ERROR), settings.status.value.error)
        assertTrue(retryWaits())
    }

    @Test
    fun aRefusedRequestIsNotTriedAgain() {
        answering(HTTP_BAD_REQUEST, "").use {
            assertEquals(ListenableWorker.Result.success(), runWorker())
        }
        assertTrue(!retryWaits())
    }
}

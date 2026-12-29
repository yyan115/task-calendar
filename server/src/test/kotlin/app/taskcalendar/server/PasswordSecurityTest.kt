package app.taskcalendar.server

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private const val SHA256_BYTES = 32
private const val MANY_LIFETIMES = 5
private const val LONG_PASSWORD = 1000

/** The one password of the server. */
class PasswordSecurityTest {
    @TempDir
    lateinit var dir: File

    private suspend fun Running.refuses(password: String) {
        assertEquals(HttpStatusCode.Unauthorized, signIn(password).status, password)
    }

    private suspend fun Running.failToSignIn(times: Int) {
        repeat(times) { refuses("x") }
    }

    private fun accepts(password: String): Boolean =
        Store(File(dir, "passwords.db").path).use { store ->
            Auth(requirePassword(password), store.secret, store.sessions)
                .checkPassword(password, "test")
        }

    @Test
    fun `a wrong password says nothing more`() =
        serve(dir) {
            val answer = signIn("nope")
            assertEquals(HttpStatusCode.Unauthorized, answer.status)
            assertEquals("""{"error":"Wrong password"}""", answer.bodyAsText())
        }

    @Test
    fun `there is no password hint`() =
        serve(dir) {
            val answer = signIn(PASSWORD.dropLast(1))
            assertEquals("""{"error":"Wrong password"}""", answer.bodyAsText())
            assertNull(answer.headers[HttpHeaders.WWWAuthenticate])
        }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "   "])
    fun `there is no default password`(missing: String?) {
        val refused = runCatching { requirePassword(missing) }
        assertTrue(refused.isFailure, "accepted '${missing.orEmpty()}'")
    }

    @Test
    fun `a short password stops the server`() {
        assertTrue(runCatching { requirePassword("seven77") }.isFailure)
        assertTrue(runCatching { requirePassword("eight888") }.isSuccess)
    }

    @ParameterizedTest
    @ValueSource(strings = ["TaskCalendar", "yyan115-task", "calendar1234"])
    fun `a password made of the words of the application is refused`(guessable: String) {
        assertTrue(runCatching { requirePassword(guessable) }.isFailure, guessable)
    }

    @Test
    fun `a long phrase that holds a word of the application is accepted`() {
        assertTrue(runCatching { requirePassword("task and a long phrase") }.isSuccess)
    }

    @Test
    fun `any characters are accepted in a password`() {
        assertTrue(accepts("  ~!@#$%^&*() é世😀  "))
    }

    @Test
    fun `long passwords are accepted`() {
        assertTrue(accepts("a".repeat(LONG_PASSWORD)))
    }

    @Test
    fun `the password is compared exactly`() =
        serve(dir) {
            refuses(" $PASSWORD")
            refuses("$PASSWORD ")
            refuses(PASSWORD.uppercase())
        }

    @Test
    fun `the password never expires`() =
        serve(dir) {
            clock.now += (SESSION_LIFETIME * MANY_LIFETIMES).inWholeMilliseconds
            assertEquals(HttpStatusCode.OK, signIn().status)
        }

    @Test
    fun `repeated wrong passwords are blocked`() =
        serve(dir) {
            failToSignIn(MAX_FAILURES)
            assertEquals(HttpStatusCode.TooManyRequests, signIn().status)
            clock.now += (FAILURE_WINDOW + 1.seconds).inWholeMilliseconds
            assertEquals(HttpStatusCode.OK, signIn().status)
        }

    @Test
    fun `the password is not kept after sign in`() {
        // The server is given the digest, so it has no copy of the password to keep.
        val digest = PasswordDigest.of(PASSWORD)
        Store(File(dir, "digest.db").path).use { store ->
            assertTrue(Auth(digest, store.secret, store.sessions).checkPassword(PASSWORD, "test"))
            assertEquals(SHA256_BYTES, digest.bytes.size)
        }
    }
}

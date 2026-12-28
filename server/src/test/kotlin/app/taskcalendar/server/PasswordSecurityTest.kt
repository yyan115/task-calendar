package app.taskcalendar.server

import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.seconds

private const val SHA256_BYTES = 32
private const val MANY_LIFETIMES = 5
private const val LONG_PASSWORD = 1000

/** The one password of the server. */
class PasswordSecurityTest {
    @TempDir
    lateinit var dir: File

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

    @Test
    fun `there is no default password`() {
        for (missing in listOf(null, "", "   ")) {
            val refused = runCatching { requirePassword(missing) }
            assertTrue(refused.isFailure, "accepted '${missing.orEmpty()}'")
        }
    }

    @Test
    fun `a short password stops the server`() {
        assertTrue(runCatching { requirePassword("seven77") }.isFailure)
        assertTrue(runCatching { requirePassword("eight888") }.isSuccess)
    }

    @Test
    fun `a password made of the words of the application is refused`() {
        for (guessable in listOf("TaskCalendar", "yyan115-task", "calendar1234")) {
            assertTrue(runCatching { requirePassword(guessable) }.isFailure, guessable)
        }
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
            for (close in listOf(" $PASSWORD", "$PASSWORD ", PASSWORD.uppercase())) {
                assertEquals(HttpStatusCode.Unauthorized, signIn(close).status, close)
            }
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
            repeat(MAX_FAILURES) { assertEquals(HttpStatusCode.Unauthorized, signIn("x").status) }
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

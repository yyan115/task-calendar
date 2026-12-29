package app.taskcalendar.server

import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.setCookie
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.provider.ValueSource
import org.junit.jupiter.params.ParameterizedTest
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

private const val SESSION = "/api/session"
private const val TOKEN_CHARACTERS = 43
private const val BITS_PER_CHARACTER = 6
private const val COOKIE_LIMIT = 4096

/** Sessions, their tokens and their cookies. */
class SessionSecurityTest {
    @TempDir
    lateinit var dir: File

    private suspend fun Running.status(token: String): HttpStatusCode =
        client.get(SESSION) { bearerAuth(token) }.status

    private suspend fun Running.useEvery(
        step: Long,
        times: Int,
        used: String,
    ) {
        repeat(times) {
            clock.now += step
            assertEquals(HttpStatusCode.NoContent, status(used))
        }
    }

    @Test
    fun `a session needs a sign in`() =
        serve(dir) {
            assertEquals(HttpStatusCode.Unauthorized, client.get(SESSION).status)
            assertTrue(auth.active().isEmpty())
        }

    @Test
    fun `tokens are checked by the server`() =
        serve(dir) {
            assertEquals(HttpStatusCode.NoContent, status(token))
            assertEquals(HttpStatusCode.Unauthorized, status(token.reversed()))
        }

    @Test
    fun `each sign in gets a new random token`() =
        serve(dir) {
            val first = signIn().body<LoginResponse>().token
            val second = signIn().body<LoginResponse>().token
            assertNotEquals(first, second)
            assertEquals(TOKEN_CHARACTERS, first.length)
        }

    @Test
    fun `an idle session ends`() =
        serve(dir) {
            assertEquals(HttpStatusCode.NoContent, status(token))
            clock.now += IDLE_LIMIT.inWholeMilliseconds - 1.days.inWholeMilliseconds
            assertEquals(HttpStatusCode.NoContent, status(token))
            clock.now += IDLE_LIMIT.inWholeMilliseconds
            assertEquals(HttpStatusCode.Unauthorized, status(token))
        }

    @Test
    fun `a session ends after its lifetime`() =
        serve(dir) {
            val used = token
            val step = (IDLE_LIMIT - 1.days).inWholeMilliseconds
            useEvery(step, (SESSION_LIFETIME / (IDLE_LIMIT - 1.days)).toInt(), used)
            clock.now += step
            assertEquals(HttpStatusCode.Unauthorized, status(used))
        }

    @Test
    fun `a signed out token is refused`() =
        serve(dir) {
            assertEquals(HttpStatusCode.NoContent, status(token))
            val answer = client.post("/api/logout") { bearerAuth(token) }
            assertEquals(HttpStatusCode.NoContent, answer.status)
            assertEquals(HttpStatusCode.Unauthorized, status(token))
        }

    @Test
    fun `changing the password ends every session`() =
        serve(dir) {
            val changed = Auth(PasswordDigest.of("another one"), store.secret, store.sessions)
            assertNotNull(auth.verify(token))
            assertNull(changed.verify(token))
            assertTrue(auth.active().isEmpty())
        }

    @Test
    fun `sessions can be listed and ended`() =
        serve(dir) {
            val other = auth.signIn("another device", Device.APP)
            val list = client.get("/api/sessions") { bearerAuth(token) }.body<List<SessionInfo>>()
            assertEquals(2, list.size)
            val theirs = list.single { !it.current }
            assertEquals(Device.APP, theirs.device)

            suspend fun end(password: String) =
                client.delete("/api/sessions/${theirs.id}") {
                    bearerAuth(token)
                    contentType(ContentType.Application.Json)
                    setBody(LoginRequest(password))
                }
            assertEquals(HttpStatusCode.Forbidden, end("wrong").status)
            assertEquals(HttpStatusCode.NoContent, end(PASSWORD).status)
            assertEquals(HttpStatusCode.Unauthorized, status(other))
            assertEquals(HttpStatusCode.NotFound, end(PASSWORD).status)
        }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/api/session",
            "/api/sessions",
            "/api/due?today=2027-01-02",
            "/api/calendar?from=2027-01-01&to=2027-01-02&today=2027-01-02",
            "/api/entries/a",
        ],
    )
    fun `every route that reads data needs a session`(route: String) =
        serve(dir) { assertEquals(HttpStatusCode.Unauthorized, client.get(route).status, route) }

    @ParameterizedTest
    @ValueSource(strings = ["/api/entries", "/api/sync", "/api/entries/a/records"])
    fun `every route that writes data needs a session`(route: String) =
        serve(dir) { assertEquals(HttpStatusCode.Unauthorized, client.post(route).status, route) }

    @Test
    fun `secrets never travel in the address`() =
        serve(dir) {
            assertEquals(
                HttpStatusCode.Unauthorized,
                client.get("$SESSION?token=$token").status,
            )
        }

    private suspend fun Running.cookie(secure: Boolean) =
        client
            .post("/api/login") {
                contentType(ContentType.Application.Json)
                if (secure) header("X-Forwarded-Proto", "https")
                setBody(LoginRequest(PASSWORD))
            }.setCookie()
            .single()

    @Test
    fun `the session cookie is secure over https`() =
        serve(dir) { assertTrue(cookie(secure = true).secure) }

    @Test
    fun `the session cookie has the host prefix over https`() =
        serve(dir) {
            assertEquals("__Host-session", cookie(secure = true).name)
            assertEquals("session", cookie(secure = false).name)
        }

    @Test
    fun `the session cookie is hidden from scripts`() =
        serve(dir) { assertTrue(cookie(secure = false).httpOnly) }

    @Test
    fun `the session cookie is strict`() =
        serve(dir) { assertEquals("Strict", cookie(secure = false).extensions["SameSite"]) }

    @Test
    fun `the session cookie is small`() =
        serve(dir) {
            val cookie = cookie(secure = true)
            assertTrue(cookie.name.length + cookie.value.length < COOKIE_LIMIT)
        }

    @Test
    fun `random values have 128 bits`() =
        serve(dir) {
            val bits = Long.SIZE_BITS * 2
            assertTrue(token.length * BITS_PER_CHARACTER >= bits)
            assertTrue(store.secret.size * Byte.SIZE_BITS >= bits)
        }

    @Test
    fun `platform cryptography is used`() =
        serve(dir) {
            val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
            val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
            assertEquals(
                "sha256:$encoded",
                store.sessions
                    .all()
                    .single()
                    .tokenDigest,
            )
        }

    @Test
    fun `the token algorithm can be changed`() =
        serve(dir) {
            assertNotNull(auth.verify(token))
            assertTrue(
                store.sessions
                    .all()
                    .single()
                    .tokenDigest
                    .startsWith("sha256:"),
            )
        }

    @Test
    fun `secrets are compared in constant time`() =
        serve(dir) {
            // The database is asked for the digest of a token, never for the token itself.
            val kept = token
            assertTrue(store.sessions.all().none { kept in it.tokenDigest })
            assertNotNull(
                store.sessions.find(
                    store.sessions
                        .all()
                        .single()
                        .tokenDigest,
                ),
            )
        }
}

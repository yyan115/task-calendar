package app.taskcalendar.server

import app.taskcalendar.core.Entry
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.options
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.routing.RoutingNode
import io.ktor.server.routing.getAllRoutes
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import kotlin.test.assertTrue

private const val DUE = "/api/due?today=2027-01-02"
private const val PAGE = "<!doctype html><title>Page</title>"
private const val HTTPS = "X-Forwarded-Proto"

/** What the server says in its answers, and what it serves. */
class AnswerSecurityTest {
    @TempDir
    lateinit var dir: File

    /** A web folder with a page, a script and things that must never be served. */
    private fun web(): File {
        val web = File(dir, "web")
        File(web, "assets").mkdirs()
        File(web, ".git").mkdirs()
        File(web, "index.html").writeText(PAGE)
        File(web, "assets/app.js").writeText("export {}")
        File(web, ".git/config").writeText("[core]")
        File(web, ".env").writeText("APP_PASSWORD=x")
        File(web, "notes.md").writeText("notes")
        File(dir, "secret.txt").writeText("secret")
        return web
    }

    private suspend fun Running.page(path: String): HttpResponse = client.get(path)

    private suspend fun Running.data(): HttpResponse = client.get(DUE) { bearerAuth(token) }

    private fun refusesFrames(answer: HttpResponse) {
        val policy = answer.headers["Content-Security-Policy"].orEmpty()
        assertTrue("frame-ancestors 'none'" in policy)
    }

    private fun namesItsType(answer: HttpResponse) {
        assertTrue(answer.contentType() != null, answer.toString())
    }

    private suspend fun revealsNothing(answer: HttpResponse) {
        assertNull(answer.headers[HttpHeaders.Server])
        assertNull(answer.headers["X-Powered-By"])
        assertTrue("ktor" !in answer.bodyAsText().lowercase())
    }

    private fun header(
        name: String,
        onPage: String,
        onData: String = onPage,
    ) = serve(dir, web()) {
        assertEquals(onPage, page("/").headers[name])
        assertEquals(onData, data().headers[name])
    }

    @Test
    fun `content types are not sniffed`() = header("X-Content-Type-Options", "nosniff")

    @Test
    fun `no referrer is sent`() = header("Referrer-Policy", "no-referrer")

    @Test
    fun `the page opener policy is same origin`() =
        header("Cross-Origin-Opener-Policy", "same-origin")

    @Test
    fun `resources are not shared across origins`() =
        header("Cross-Origin-Resource-Policy", "same-origin")

    @ParameterizedTest
    @ValueSource(strings = ["default-src 'self'", "object-src 'none'", "base-uri 'none'"])
    fun `content security policy is sent`(part: String) =
        serve(dir, web()) {
            val policy = page("/").headers["Content-Security-Policy"].orEmpty()
            assertTrue(part in policy, part)
        }

    @Test
    fun `the page cannot be framed`() = serve(dir, web()) { refusesFrames(page("/")) }

    @Test
    fun `an answer with data cannot be framed`() = serve(dir) { refusesFrames(data()) }

    @Test
    fun `api answers cannot be rendered as pages`() =
        serve(dir) {
            val policy = data().headers["Content-Security-Policy"].orEmpty()
            assertTrue("default-src 'none'" in policy && "sandbox" in policy)
        }

    @Test
    fun `transport security header is sent over https`() =
        serve(dir) {
            val secure = client.get("/api/health") { header(HTTPS, "https") }
            val plain = client.get("/api/health")
            val policy = secure.headers[HttpHeaders.StrictTransportSecurity]
            assertEquals("max-age=31536000; includeSubDomains", policy)
            assertNull(plain.headers[HttpHeaders.StrictTransportSecurity])
        }

    @Test
    fun `plain http is refused, not redirected`() {
        val outside = Peer("203.0.113.7", "http")
        assertTrue(!outside.isAllowed)
    }

    @Test
    fun `no cross origin access is allowed`() =
        serve(dir) {
            val answer =
                client.options(DUE) {
                    header(HttpHeaders.Origin, "https://evil.example")
                    header(HttpHeaders.AccessControlRequestMethod, "GET")
                }
            assertNull(answer.headers[HttpHeaders.AccessControlAllowOrigin])
            assertNull(data().headers[HttpHeaders.AccessControlAllowOrigin])
        }

    @Test
    fun `answers are never cached`() =
        serve(dir) {
            assertEquals("no-store", data().headers[HttpHeaders.CacheControl])
        }

    @Test
    fun `every answer names its content type`() =
        serve(dir, web()) {
            namesItsType(page("/"))
            namesItsType(page("/assets/app.js"))
            namesItsType(data())
            namesItsType(signIn("x"))
        }

    @Test
    fun `answers are encoded as JSON`() =
        serve(dir) {
            val _ = send("/api/entries", draft("""say "hi" now"""))
            val answer = data()
            assertEquals(ContentType.Application.Json, answer.contentType()?.withoutParameters())
            assertTrue("""say \"hi\" now""" in answer.bodyAsText())
        }

    @Test
    fun `no versions are revealed`() =
        serve(dir, web()) {
            revealsNothing(page("/"))
            revealsNothing(data())
            revealsNothing(page("/api/health"))
            revealsNothing(page("/nothing"))
        }

    @Test
    fun `only the needed data is answered`() =
        serve(dir) {
            val session = data().bodyAsText()
            assertTrue("password" !in session && "secret" !in session)
            val entry = send("/api/entries", draft()).body<Entry>()
            val answer = signIn().bodyAsText()
            assertTrue(Regex("""\{"token":"[\w-]+"}""").matches(answer), answer)
            assertEquals("Water plants", entry.title)
        }

    @Test
    fun `nothing is sent to another party`() =
        serve(dir, web()) {
            val policy = page("/").headers["Content-Security-Policy"].orEmpty()
            assertTrue("default-src 'self'" in policy && "http" !in policy)
        }

    @ParameterizedTest
    @ValueSource(strings = ["/../secret.txt", "/%2e%2e/secret.txt", "/assets/..%2f..%2fsecret.txt"])
    fun `served files cannot leave the web folder`(way: String) =
        serve(dir, web()) { assertTrue(page(way).bodyAsText() != "secret", way) }

    @ParameterizedTest
    @ValueSource(strings = ["/.git/config", "/.env"])
    fun `no source control files are served`(path: String) =
        serve(dir, web()) {
            assertTrue(page(path).status.value >= HttpStatusCode.BadRequest.value, path)
        }

    @Test
    fun `only the files of the web page are served`() =
        serve(dir, web()) {
            assertEquals(HttpStatusCode.OK, page("/assets/app.js").status)
            assertTrue(page("/notes.md").status.value >= HttpStatusCode.BadRequest.value)
        }

    @Test
    fun `folders are not listed`() =
        serve(dir, web()) {
            val answer = page("/assets/")
            assertTrue("app.js" !in answer.bodyAsText())
        }

    @Test
    fun `missing files are not found`() =
        serve(dir, web()) {
            assertEquals(PAGE, page("/").bodyAsText())
            assertEquals(HttpStatusCode.NotFound, page("/account.css").status)
            assertEquals(HttpStatusCode.NotFound, page("/api/entries.js").status)
        }

    @Test
    fun `there is no debug mode`() {
        // The server as it is started, not the test host, which always runs in development mode.
        assertTrue(!serverOf(0) {}.application.developmentMode)
    }

    @Test
    fun `only documented routes exist`() {
        val found = mutableSetOf<String>()
        Store(File(dir, "routes.db").path).use { store ->
            testApplication {
                val auth = Auth(PasswordDigest.of(PASSWORD), store.secret, store.sessions)
                application {
                    taskCalendar(store, auth)
                    routing { found += (this as RoutingNode).getAllRoutes().map { it.toString() } }
                }
                val _ = client.get("/api/health")
            }
        }
        val documented = File("src/test/resources/routes.txt").readLines().toSet()
        assertEquals(documented, found.filter { it.startsWith("/api") }.toSet())
    }
}

package app.taskcalendar.server

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.joran.JoranConfigurator
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.LoggerFactory
import java.io.File
import kotlin.test.assertTrue

/** What the server writes to its log about security. */
class LogSecurityTest {
    @TempDir
    lateinit var dir: File

    private val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
    private val written = ListAppender<ILoggingEvent>().also { it.start() }

    init {
        root.addAppender(written)
    }

    private val requests = LoggerFactory.getLogger("requests") as Logger

    @AfterEach
    fun detach() {
        requests.level = null
        val _ = root.detachAppender(written)
    }

    private fun lines(): List<String> = written.list.toList().map { it.formattedMessage }

    private fun assertLogged(vararg parts: String) =
        assertTrue(
            lines().any { line -> parts.all { it in line } },
            "no line with ${parts.toList()} in ${lines()}",
        )

    @Test
    fun `the log level comes from the environment`() {
        val context = LoggerContext().apply { putProperty("LOG_LEVEL", "WARN") }
        val configurator = JoranConfigurator()
        configurator.context = context
        configurator.doConfigure(checkNotNull(javaClass.getResource("/logback.xml")))
        assertEquals(Level.WARN, context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).level)
    }

    @Test
    fun `each request is written when the log level asks for it`() =
        serve(dir) {
            requests.level = Level.DEBUG
            client.get("/api/health?key=hidden")
            assertLogged("received GET /api/health")
            assertLogged("answered /api/health with 200")
            assertTrue(lines().none { "hidden" in it })
        }

    @Test
    fun `sign ins are logged`() =
        serve(dir) {
            val _ = signIn()
            assertLogged("client=localhost", "event=signed in")
        }

    @Test
    fun `failed sign ins are logged`() =
        serve(dir) {
            val _ = signIn("nope")
            assertLogged("event=refused", "path=/api/login", "reason=wrong password")
        }

    @Test
    fun `security events are logged with time, client and action`() =
        serve(dir) {
            val _ = signIn()
            val event = written.list.single { "signed in" in it.formattedMessage }
            assertTrue(event.timeStamp > 0 && "client=" in event.formattedMessage)
        }

    @Test
    fun `refused requests are logged`() =
        serve(dir) {
            client.get("/api/session")
            val _ = send("/api/entries", draft(" "))
            assertLogged("path=/api/session", "reason=not signed in")
            assertLogged("path=/api/entries", "reason=Title required")
        }

    @Test
    fun `secrets are not logged`() =
        serve(dir) {
            val _ = signIn()
            val _ = signIn("a secret guess")
            client.get("/api/due?today=2027-01-02") { bearerAuth(token) }
            val all = lines().joinToString()
            assertTrue(PASSWORD !in all && token !in all && "a secret guess" !in all)
        }

    @Test
    fun `logged text cannot forge entries`() =
        serve(dir) {
            client.get("/api/due?today=%0Aclient=admin") { bearerAuth(token) }
            assertTrue(lines().none { '\n' in it })
            assertEquals("a b c", printable("a\nb\tc"))
        }

    @Test
    fun `unexpected errors are logged`() =
        serve(dir) {
            val used = token
            store.close()
            val answer = client.get("/api/due?today=2027-01-02") { bearerAuth(used) }
            assertEquals(HttpStatusCode.InternalServerError, answer.status)
            assertLogged("Request failed")
        }

    @Test
    fun `unexpected errors say nothing internal`() =
        serve(dir) {
            val used = token
            store.close()
            val answer = client.get("/api/due?today=2027-01-02") { bearerAuth(used) }
            assertEquals("""{"error":"Server error"}""", answer.bodyAsText())
        }
}

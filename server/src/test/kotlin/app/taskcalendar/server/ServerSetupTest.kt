package app.taskcalendar.server

import app.taskcalendar.core.AppJson
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryType
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.mutableOriginConnectionPoint
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.URI
import java.sql.SQLException

private const val HEALTHY = """{"status":"ok"}"""
private const val OUTSIDE_ADDRESS = "203.0.113.7"

/** Makes every request look as if it came from outside the local network. */
private val FromOutside =
    createApplicationPlugin("FromOutside") {
        onCall { call -> call.mutableOriginConnectionPoint.remoteAddress = OUTSIDE_ADDRESS }
    }

/** How the server starts, keeps its database and writes its messages. */
class ServerSetupTest {
    @TempDir
    lateinit var dir: File

    @Test
    fun `plain HTTP from outside the local network is refused`() {
        Store(File(dir, "outside.db").path).use { store ->
            testApplication {
                val auth = Auth(PasswordDigest.of(PASSWORD), store.secret, store.sessions)
                application {
                    install(FromOutside)
                    taskCalendar(store, auth)
                }
                val answer = client.get("/api/health")
                assertEquals(HttpStatusCode.Forbidden, answer.status)
                assertTrue("HTTPS" in answer.bodyAsText())
            }
        }
    }

    @Test
    fun `the memory of the rate limit is emptied once it holds too many clients`() {
        testApplication {
            application {
                install(ContentNegotiation) { json(AppJson) }
                install(RateLimit) {
                    burst = 1
                    perSecond = 0
                    mostClients = 1
                }
                routing { get("/") { call.respond(HttpStatusCode.NoContent) } }
            }
            val from =
                suspend { address: String ->
                    client.get("/") { header("X-Forwarded-For", address) }.status
                }
            val clients = listOf("10.0.0.1", "10.0.0.1", "10.0.0.2", "10.0.0.3", "10.0.0.1")
            val statuses = clients.map { from(it) }
            val allowed = HttpStatusCode.NoContent
            // The second request of a client is refused until its allowance is forgotten.
            val expected =
                listOf(allowed, HttpStatusCode.TooManyRequests, allowed, allowed, allowed)
            assertEquals(expected, statuses)
        }
    }

    @Test
    fun `a database of an earlier server is brought up to date`() {
        val path = File(dir, "earlier.db").path
        SqlDatabase(path).use { database ->
            database.execute("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            val table = "(id TEXT PRIMARY KEY, body TEXT NOT NULL, seq INTEGER NOT NULL)"
            database.execute("CREATE TABLE entries $table")
            database.execute("CREATE TABLE records $table")
            database.setMeta("serverId", "kept")
            database.setMeta("secret", "c2VjcmV0")
            database.setMeta("seq", "7")
            database.execute("PRAGMA user_version = 1")
        }
        Store(path).use { store ->
            assertEquals("kept", store.serverId)
            assertEquals(emptyList<Session>(), store.sessions.all())
        }
    }

    @Test
    fun `the session cookie of HTTPS signs a request in`() =
        serve(dir) {
            val answer =
                client.get("/api/session") {
                    header(HttpHeaders.Cookie, "__Host-session=$token")
                }
            assertEquals(HttpStatusCode.NoContent, answer.status)
        }

    @Test
    fun `a refusal without a reason of its own still says it is invalid`() {
        Store(File(dir, "reason.db").path).use { store ->
            testApplication {
                application {
                    taskCalendar(
                        store,
                        Auth(PasswordDigest.of(PASSWORD), store.secret, store.sessions),
                    )
                    routing { get("/refused") { throw IllegalArgumentException() } }
                }
                val answer = client.get("/refused")
                assertEquals(HttpStatusCode.BadRequest, answer.status)
                assertTrue("Invalid request" in answer.bodyAsText())
            }
        }
    }

    @Test
    fun `messages survive with every optional field set or left out`() {
        val detail =
            EntryDetail(
                Entry("e1", "A", EntryType.TASK, saturday, scheduleFrom = 1, updatedAt = 1),
                null,
                saturday,
                emptyList(),
            )
        val text = AppJson.encodeToString(EntryDetail.serializer(), detail)
        assertEquals(detail, AppJson.decodeFromString(EntryDetail.serializer(), text))
        val request =
            AppJson.decodeFromString(
                ResultRequest.serializer(),
                """{"dueDate":"2027-01-02","action":"DONE","actedDate":"2027-01-02"}""",
            )
        assertEquals("", request.remark)
        val lean = Json { encodeDefaults = false }
        for (json in listOf(AppJson, lean)) {
            for (value in listOf(request, request.copy(remark = "kept"))) {
                val written = json.encodeToString(ResultRequest.serializer(), value)
                assertEquals(value, json.decodeFromString(ResultRequest.serializer(), written))
            }
        }
        val error = ErrorResponse("no")
        val refusal = AppJson.encodeToString(ErrorResponse.serializer(), error)
        assertEquals(error, AppJson.decodeFromString(ErrorResponse.serializer(), refusal))
        val session = SessionInfo("s", "c", Device.APP, 1, 2, current = false)
        val sessions = AppJson.encodeToString(SessionInfo.serializer(), session)
        assertEquals(session, AppJson.decodeFromString(SessionInfo.serializer(), sessions))
        for (serializer in listOf(LoginRequest.serializer(), LoginResponse.serializer())) {
            assertThrows(IllegalArgumentException::class.java) {
                val _ = AppJson.decodeFromString(serializer, "{}")
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            val _ = AppJson.decodeFromString(ErrorResponse.serializer(), "{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            val _ = AppJson.decodeFromString(ResultRequest.serializer(), "{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            val _ = AppJson.decodeFromString(EntryDetail.serializer(), "{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            val _ = AppJson.decodeFromString(SessionInfo.serializer(), "{}")
        }
    }

    @Test
    fun `a change that fails is undone, and a failed undo is reported`() {
        SqlDatabase(File(dir, "undo.db").path).use { database ->
            database.execute("CREATE TABLE notes (text TEXT)")
            val failed =
                runCatching {
                    database.transaction {
                        database.execute("INSERT INTO notes VALUES ('a')")
                        error("stop")
                    }
                }
            assertTrue(failed.isFailure)
            assertEquals(
                emptyList<String>(),
                database.query("SELECT text FROM notes") { it.getString(1) },
            )
            assertThrows(SQLException::class.java) {
                database.transaction {
                    database.close()
                    error("stop")
                }
            }
        }
    }

    @Test
    fun `an existing database is opened as it is`() {
        val path = File(dir, "again.db").path
        val first = Store(path).use { it.serverId }
        assertEquals(first, Store(path).use { it.serverId })
    }

    @Test
    fun `the server is set up from the environment`() {
        val web = File(dir, "web").apply { mkdirs() }
        val settings =
            mapOf(
                "APP_PASSWORD" to PASSWORD,
                "DATA_DIR" to File(dir, "data").path,
                "WEB_DIR" to web.path,
                "PORT" to "0",
            )
        val server = configuredServer(settings).start(wait = false)
        try {
            val port =
                runBlocking {
                    server.engine
                        .resolvedConnectors()
                        .first()
                        .port
                }
            val health = URI("http://127.0.0.1:$port/api/health").toURL().readText()
            assertEquals(HEALTHY, health)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `without settings for them the port and the data folder have defaults`() {
        val data = File("data")
        val existed = data.exists()
        try {
            val _ = configuredServer(mapOf("APP_PASSWORD" to PASSWORD))
            assertTrue(data.isDirectory)
        } finally {
            if (!existed) {
                val _ = data.deleteRecursively()
            }
        }
    }

    @Test
    fun `the server does not start without a password`() {
        assertThrows(IllegalArgumentException::class.java) { main() }
    }
}

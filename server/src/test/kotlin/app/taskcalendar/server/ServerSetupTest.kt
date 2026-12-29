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
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.URI
import java.sql.SQLException
import kotlin.test.assertTrue

private val LeanJson = Json { encodeDefaults = false }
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
    fun `an entry without a record or history survives as JSON`() {
        val entry = Entry("e1", "A", EntryType.TASK, saturday, scheduleFrom = 1, updatedAt = 1)
        assertSurvives(EntryDetail.serializer(), EntryDetail(entry, null, saturday, emptyList()))
    }

    @Test
    fun `a result without a remark is read with an empty one`() {
        assertEquals("", requestWithoutRemark().remark)
    }

    @Test
    fun `a result survives with its empty remark written or left out`() {
        assertSurvives(ResultRequest.serializer(), requestWithoutRemark())
        assertSurvives(ResultRequest.serializer(), requestWithoutRemark(), LeanJson)
    }

    @Test
    fun `a result survives with a remark`() {
        val kept = requestWithoutRemark().copy(remark = "kept")
        assertSurvives(ResultRequest.serializer(), kept)
        assertSurvives(ResultRequest.serializer(), kept, LeanJson)
    }

    @Test
    fun `an error and a session survive as JSON`() {
        assertSurvives(ErrorResponse.serializer(), ErrorResponse("no"))
        val session = SessionInfo("s", "c", Device.APP, 1, 2, current = false)
        assertSurvives(SessionInfo.serializer(), session)
    }

    @Test
    fun `a message without its required fields is refused`() {
        refusesEmpty(LoginRequest.serializer())
        refusesEmpty(LoginResponse.serializer())
        refusesEmpty(ErrorResponse.serializer())
        refusesEmpty(ResultRequest.serializer())
        refusesEmpty(EntryDetail.serializer())
        refusesEmpty(SessionInfo.serializer())
    }

    private fun requestWithoutRemark(): ResultRequest =
        AppJson.decodeFromString(
            ResultRequest.serializer(),
            """{"dueDate":"2027-01-02","action":"DONE","actedDate":"2027-01-02"}""",
        )

    private fun <T> assertSurvives(
        serializer: KSerializer<T>,
        value: T,
        json: Json = AppJson,
    ) {
        assertEquals(
            value,
            json.decodeFromString(serializer, json.encodeToString(serializer, value)),
        )
    }

    private fun refusesEmpty(serializer: KSerializer<*>) {
        assertThrows(IllegalArgumentException::class.java) {
            val _ = AppJson.decodeFromString(serializer, "{}")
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
        leavingNoTrace(data) {
            val _ = configuredServer(mapOf("APP_PASSWORD" to PASSWORD))
            assertTrue(data.isDirectory)
        }
    }

    /** Removes what [block] creates at [folder], and nothing that was there before. */
    private fun leavingNoTrace(
        folder: File,
        block: () -> Unit,
    ) {
        val existed = folder.exists()
        try {
            block()
        } finally {
            if (!existed) {
                val _ = folder.deleteRecursively()
            }
        }
    }

    @Test
    fun `the server does not start without a password`() {
        assertThrows(IllegalArgumentException::class.java) { main() }
    }
}

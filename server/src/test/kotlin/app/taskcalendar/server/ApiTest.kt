package app.taskcalendar.server

import app.taskcalendar.core.Action
import app.taskcalendar.core.AgendaItem
import app.taskcalendar.core.AppJson
import app.taskcalendar.core.DueList
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Handling
import app.taskcalendar.core.ItemState
import app.taskcalendar.core.Record
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import app.taskcalendar.core.SyncRequest
import app.taskcalendar.core.SyncResponse
import app.taskcalendar.core.createEntry
import app.taskcalendar.core.recordResult
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.setCookie
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

private const val PASSWORD = "correct horse"

class ApiTest {
    @TempDir
    lateinit var dir: File

    private val saturday = LocalDate.parse("2027-01-02")

    private fun draft(title: String = "Water plants") =
        EntryDraft(
            title = title,
            type = EntryType.TASK,
            date = saturday,
            repeat = Repeat(RepeatUnit.WEEK, 1),
            alertTime = LocalTime.NOON,
        )

    private fun run(block: suspend ApplicationTestBuilder.(HttpClient, String) -> Unit) {
        Store(File(dir, "test.db").path).use { store ->
            testApplication {
                val auth = Auth(PASSWORD, store.secret)
                application { taskCalendar(store, auth) }
                val client = createClient { install(ContentNegotiation) { json(AppJson) } }
                block(client, auth.issueToken())
            }
        }
    }

    private suspend inline fun <reified T : Any> HttpClient.postJson(
        url: String,
        token: String,
        body: T,
    ) = post(url) {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    @Test
    fun `data needs a valid password or token`() =
        run { client, _ ->
            assertEquals(
                HttpStatusCode.Unauthorized,
                client.get("/api/due?today=2027-01-02").status,
            )
            assertEquals(
                HttpStatusCode.Unauthorized,
                client.get("/api/due?today=2027-01-02") { bearerAuth("123.abc") }.status,
            )
            val wrong =
                client.post("/api/login") {
                    contentType(ContentType.Application.Json)
                    setBody(LoginRequest("nope"))
                }
            assertEquals(HttpStatusCode.Unauthorized, wrong.status)
            val right =
                client.post("/api/login") {
                    contentType(ContentType.Application.Json)
                    setBody(LoginRequest(PASSWORD))
                }
            assertEquals(HttpStatusCode.OK, right.status)
            val cookie = right.setCookie().single { it.name == "session" }
            assertTrue(cookie.httpOnly)
            val withCookie =
                client.get("/api/session") {
                    headers.append("Cookie", "session=${right.body<LoginResponse>().token}")
                }
            assertEquals(HttpStatusCode.NoContent, withCookie.status)
        }

    @Test
    fun `repeated wrong passwords are blocked`() =
        run { client, _ ->
            suspend fun attempt(password: String) =
                client
                    .post("/api/login") {
                        contentType(ContentType.Application.Json)
                        setBody(LoginRequest(password))
                    }.status
            repeat(MAX_FAILURES) { assertEquals(HttpStatusCode.Unauthorized, attempt("nope")) }
            assertEquals(HttpStatusCode.TooManyRequests, attempt(PASSWORD))
        }

    @Test
    fun `a token stops working when the password changes`() {
        val secret = ByteArray(32) { 7 }
        val token = Auth("first", secret).issueToken()
        assertTrue(Auth("first", secret).verify(token))
        assertFalse(Auth("second", secret).verify(token))
    }

    @Test
    fun `add, tick, undo, edit and delete`() =
        run { client, token ->
            val created = client.postJson("/api/entries", token, draft()).body<Entry>()
            val id = created.id

            val _ =
                client
                    .postJson(
                        "/api/entries/$id/records",
                        token,
                        ResultRequest(saturday, Action.DONE, saturday, "fine"),
                    )
            var detail = client.get("/api/entries/$id") { bearerAuth(token) }.body<EntryDetail>()
            assertEquals(saturday.plusWeeks(1), detail.pending)
            assertEquals("fine", detail.records.single().remark)

            val calendar =
                client
                    .get("/api/calendar?from=2027-01-01&to=2027-01-31&today=2027-01-03") {
                        bearerAuth(token)
                    }.body<List<AgendaItem>>()
            assertEquals(ItemState.DONE, calendar.first().state)

            client.delete("/api/entries/$id/records/$saturday") { bearerAuth(token) }
            detail = client.get("/api/entries/$id") { bearerAuth(token) }.body()
            assertEquals(saturday, detail.pending)
            assertTrue(detail.records.isEmpty())

            val renamed =
                client
                    .put("/api/entries/$id") {
                        bearerAuth(token)
                        contentType(ContentType.Application.Json)
                        setBody(draft("Feed fish"))
                    }.body<Entry>()
            assertEquals("Feed fish", renamed.title)

            assertEquals(
                HttpStatusCode.NoContent,
                client.delete("/api/entries/$id") { bearerAuth(token) }.status,
            )
            assertEquals(
                HttpStatusCode.NotFound,
                client.get("/api/entries/$id") { bearerAuth(token) }.status,
            )
            val due = client.get("/api/due?today=2027-01-02") { bearerAuth(token) }.body<DueList>()
            assertTrue(due.today.isEmpty())
        }

    @Test
    fun `invalid input is rejected with a message`() =
        run { client, token ->
            val response = client.postJson("/api/entries", token, draft(" "))
            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertTrue("Title required" in response.bodyAsText())
            assertEquals(
                HttpStatusCode.BadRequest,
                client.get("/api/due?today=soon") { bearerAuth(token) }.status,
            )
        }

    @Test
    fun `two devices ticking the same occurrence store one record`() =
        run { client, token ->
            val entry = createEntry("shared", draft(), 1000)
            val first =
                client
                    .postJson("/api/sync", token, SyncRequest(entries = listOf(entry)))
                    .body<SyncResponse>()

            val done = Handling(Action.DONE, saturday, "phone")
            val onPhone = recordResult(entry, emptyList(), saturday, done, 2000)
            val skipped = Handling(Action.SKIPPED, saturday, "other")
            val onOther = recordResult(entry, emptyList(), saturday, skipped, 3000)
            val _ =
                client
                    .postJson(
                        "/api/sync",
                        token,
                        SyncRequest(first.serverId, first.cursor, records = listOf(onOther)),
                    )
            val answer =
                client
                    .postJson(
                        "/api/sync",
                        token,
                        SyncRequest(first.serverId, first.cursor, records = listOf(onPhone)),
                    ).body<SyncResponse>()

            // The older tick loses and the device receives the stored version.
            assertEquals(listOf("other"), answer.records.map { it.remark })
            val all = client.postJson("/api/sync", token, SyncRequest()).body<SyncResponse>()
            assertEquals(1, all.records.size)
            assertFalse(all.reset)
        }

    @Test
    fun `a rejected older change returns the stored row even behind the cursor`() =
        run { client, token ->
            val entry = createEntry("a", draft("New"), 5000)
            val first =
                client
                    .postJson("/api/sync", token, SyncRequest(entries = listOf(entry)))
                    .body<SyncResponse>()
            val stale = entry.copy(title = "Old", updatedAt = 4000)
            val answer =
                client
                    .postJson(
                        "/api/sync",
                        token,
                        SyncRequest(first.serverId, first.cursor, entries = listOf(stale)),
                    ).body<SyncResponse>()
            assertEquals(listOf("New"), answer.entries.map { it.title })
        }

    @Test
    fun `a device from another server is told to send everything again`() =
        run { client, token ->
            val answer =
                client
                    .postJson("/api/sync", token, SyncRequest(serverId = "other", cursor = 3))
                    .body<SyncResponse>()
            assertTrue(answer.reset)
        }

    @Test
    fun `data survives a restart`() {
        val path = File(dir, "restart.db").path
        val entry = createEntry("kept", draft(), 1)
        val record: Record =
            recordResult(entry, emptyList(), saturday, Handling(Action.DONE, saturday), 2)
        val serverId =
            Store(path).use {
                it.save(entry)
                it.save(record)
                it.serverId
            }
        Store(path).use {
            assertEquals(serverId, it.serverId)
            assertEquals(entry, it.entry("kept"))
            assertEquals(listOf(record), it.recordsFor("kept"))
            assertNull(it.entry("missing"))
        }
    }
}

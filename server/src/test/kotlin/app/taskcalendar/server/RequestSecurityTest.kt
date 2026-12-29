package app.taskcalendar.server

import app.taskcalendar.core.DueList
import app.taskcalendar.core.Entry
import app.taskcalendar.core.MAX_TITLE
import app.taskcalendar.core.SyncRequest
import app.taskcalendar.core.SyncResponse
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import java.util.UUID
import kotlin.test.assertTrue

private const val ENTRIES = "/api/entries"
private const val DUE = "/api/due?today=2027-01-02"
private const val MANY_REQUESTS = 1300
private const val HUGE = 200_000
private const val PARALLEL = 20

/** What the server takes from a request and what it refuses. */
class RequestSecurityTest {
    @TempDir
    lateinit var dir: File

    private suspend fun Running.raw(
        body: String,
        path: String = ENTRIES,
    ) = client.post(path) {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun Running.read(vararg paths: String) {
        for (path in paths) client.get(path) { bearerAuth(token) }
    }

    private suspend fun Running.load(
        path: String,
        times: Int,
    ) {
        repeat(times) { client.get(path) }
    }

    private suspend fun Running.titles(): List<String> =
        client.get(DUE) { bearerAuth(token) }.body<DueList>().let { due ->
            (due.overdue + due.today + due.upcoming).map { it.title }
        }

    @Test
    fun `input is decoded once`() =
        serve(dir) {
            val title = "%2541 &amp; &#x3c;"
            assertEquals(HttpStatusCode.Created, send(ENTRIES, draft(title)).status)
            assertEquals(listOf(title), titles())
        }

    @Test
    fun `database queries take parameters`() =
        serve(dir) {
            val title = "x'); DROP TABLE entries; --"
            assertEquals(HttpStatusCode.Created, send(ENTRIES, draft(title)).status)
            assertEquals(listOf(title), titles())
            val missing = client.get("$ENTRIES/' OR '1'='1") { bearerAuth(token) }
            assertEquals(HttpStatusCode.NotFound, missing.status)
        }

    @Test
    fun `nothing evaluates input as code`() =
        serve(dir) {
            val title = "\${7*7} {{7*7}} <script>alert(1)</script>"
            assertEquals(HttpStatusCode.Created, send(ENTRIES, draft(title)).status)
            assertEquals(listOf(title), titles())
        }

    @Test
    fun `input over the limits is refused`() =
        serve(dir) {
            val atLimit = send(ENTRIES, draft("a".repeat(MAX_TITLE)))
            val over = send(ENTRIES, draft("a".repeat(MAX_TITLE + 1)))
            assertEquals(HttpStatusCode.Created, atLimit.status)
            assertEquals(HttpStatusCode.BadRequest, over.status)
        }

    @ParameterizedTest
    @ValueSource(strings = ["0", "-1", "100000", "99999999999999999999"])
    fun `numbers out of range are refused`(interval: String) =
        serve(dir) {
            val body =
                """{"title":"a","type":"TASK","date":"2027-01-02",""" +
                    """"repeat":{"unit":"DAY","interval":$interval}}"""
            assertEquals(HttpStatusCode.BadRequest, raw(body).status, interval)
        }

    @Test
    fun `patterns over input finish quickly`() =
        serve(dir) {
            val id = "${"a-".repeat(HUGE / 4)}!"
            val body =
                """{"entries":[],"records":[{"entryId":"$id","dueDate":"2027-01-02",
                |"action":"DONE","actedDate":"2027-01-02","actedAt":1,"updatedAt":1}]}
                """.trimMargin()
            assertEquals(HttpStatusCode.BadRequest, raw(body, "/api/sync").status)
        }

    @Test
    fun `unknown types cannot be deserialized`() =
        serve(dir) {
            val body = """{"title":"a","type":"java.lang.Runtime","date":"2027-01-02"}"""
            assertEquals(HttpStatusCode.BadRequest, raw(body).status)
        }

    @ParameterizedTest
    @ValueSource(strings = ["{title:'a'}", "title=a", "<a/>", "[1,2]"])
    fun `one parser reads every request`(body: String) =
        serve(dir) { assertEquals(HttpStatusCode.BadRequest, raw(body).status, body) }

    @Test
    fun `a date that is not one is refused as invalid input`() =
        serve(dir) {
            val body = """{"title":"a","type":"TASK","date":"2027-13-02"}"""
            assertEquals(HttpStatusCode.BadRequest, raw(body).status)
        }

    @Test
    fun `a date that is not one is refused as invalid input`() =
        serve(dir) {
            val body = """{"title":"a","type":"TASK","date":"2027-13-02"}"""
            assertEquals(HttpStatusCode.BadRequest, raw(body).status)
        }

    @Test
    fun `types of input are checked`() =
        serve(dir) {
            val body = """{"title":["a"],"type":"TASK","date":20270102}"""
            assertEquals(HttpStatusCode.BadRequest, raw(body).status)
        }

    @Test
    fun `the server validates what the clients validate`() =
        serve(dir) {
            assertEquals(HttpStatusCode.BadRequest, send(ENTRIES, draft(" ")).status)
            assertTrue(titles().isEmpty())
        }

    @Test
    fun `inconsistent values are refused`() =
        serve(dir) {
            val body =
                """{"title":"a","type":"REMINDER","date":"2027-01-02",""" +
                    """"startTime":"15:00","endTime":"14:00"}"""
            assertEquals(HttpStatusCode.BadRequest, raw(body).status)
        }

    @Test
    fun `fields the client may not set are ignored`() =
        serve(dir) {
            val body =
                """{"title":"a","type":"TASK","date":"2027-01-02",""" +
                    """"id":"chosen","updatedAt":1,"deleted":true,"admin":true}"""
            val created = raw(body).body<Entry>()
            assertTrue(created.id != "chosen" && !created.deleted && created.updatedAt > 1)
        }

    @Test
    fun `a settled occurrence cannot be settled again`() =
        serve(dir) {
            val id = send(ENTRIES, draft()).body<Entry>().id
            val body =
                """{"dueDate":"2027-01-30","action":"DONE","actedDate":"2027-01-02"}"""
            assertEquals(HttpStatusCode.BadRequest, raw(body, "$ENTRIES/$id/records").status)
        }

    @Test
    fun `a repeated parameter is refused`() =
        serve(dir) {
            val answer = client.get("$DUE&today=2027-02-02") { bearerAuth(token) }
            assertEquals(HttpStatusCode.BadRequest, answer.status)
        }

    @Test
    fun `large requests are refused`() =
        serve(dir) {
            val body = """{"title":"${"a".repeat(HUGE)}","type":"TASK","date":"2027-01-02"}"""
            assertEquals(HttpStatusCode.PayloadTooLarge, raw(body).status)
        }

    @ParameterizedTest
    @ValueSource(strings = ["TRACE", "PATCH", "OPTIONS", "CONNECT", "PROPFIND"])
    fun `unused methods are refused`(name: String) =
        serve(dir) {
            val answer = client.request(DUE) { method = HttpMethod(name) }
            assertEquals(HttpStatusCode.MethodNotAllowed, answer.status, name)
        }

    @Test
    fun `cross origin requests are refused`() =
        serve(dir) {
            val site =
                send(ENTRIES, draft()) { header("Sec-Fetch-Site", "cross-site") }.status
            val origin =
                send(ENTRIES, draft()) { header(HttpHeaders.Origin, "https://evil.example") }.status
            val same = send(ENTRIES, draft()) { header("Sec-Fetch-Site", "same-origin") }.status
            assertEquals(HttpStatusCode.Forbidden, site)
            assertEquals(HttpStatusCode.Forbidden, origin)
            assertEquals(HttpStatusCode.Created, same)
        }

    @Test
    fun `reading requests change nothing`() =
        serve(dir) {
            val _ = send(ENTRIES, draft())
            val before = store.cursor()
            read(DUE, "/api/session", "/api/sessions", "/api/health")
            assertEquals(before, store.cursor())
        }

    @Test
    fun `no script is answered with data`() =
        serve(dir) {
            val answer = client.get("$DUE&callback=steal") { bearerAuth(token) }
            assertEquals(ContentType.Application.Json, answer.contentType()?.withoutParameters())
            assertTrue("steal" !in answer.bodyAsText())
        }

    private suspend fun Running.create(key: String) =
        send(ENTRIES, draft()) { header("Idempotency-Key", key) }

    @Test
    fun `a repeated request changes nothing`() =
        serve(dir) {
            val key = UUID.randomUUID().toString()
            val _ = create(key)
            val cursor = store.cursor()
            val _ = create(key)
            assertEquals(cursor, store.cursor())
            assertEquals(1, titles().size)
        }

    @Test
    fun `a repeated request is answered the same`() =
        serve(dir) {
            val key = UUID.randomUUID().toString()
            val first = create(key)
            val second = create(key)
            assertEquals(first.status, second.status)
            assertEquals(first.body<Entry>(), second.body<Entry>())
        }

    @Test
    fun `a late request cannot revive a deleted item`() =
        serve(dir) {
            val key = UUID.randomUUID().toString()
            val _ = create(key)
            client.delete("$ENTRIES/$key") { bearerAuth(token) }
            assertEquals(HttpStatusCode.NotFound, create(key).status)
            assertTrue(titles().isEmpty())
        }

    @Test
    fun `repeated requests are limited`() =
        serve(dir) {
            val answers =
                List(MANY_REQUESTS) { client.get("/api/session") { bearerAuth(token) }.status }
            assertTrue(HttpStatusCode.TooManyRequests in answers)
        }

    @Test
    fun `health is answered under load`() =
        serve(dir) {
            load("/api/session", MANY_REQUESTS)
            assertEquals(HttpStatusCode.OK, client.get("/api/health").status)
        }

    @Test
    fun `two requests at once keep the data right`() =
        serve(dir) {
            val created = inParallel(PARALLEL) { send(ENTRIES, draft()).status }
            assertEquals(List(PARALLEL) { HttpStatusCode.Created }, created)
            val all = send("/api/sync", SyncRequest()).body<SyncResponse>()
            assertEquals(PARALLEL.toLong(), all.cursor)
            assertEquals(
                PARALLEL,
                all.entries
                    .map { it.id }
                    .toSet()
                    .size,
            )
        }
}

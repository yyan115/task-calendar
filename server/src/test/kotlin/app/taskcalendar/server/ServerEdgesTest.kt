package app.taskcalendar.server

import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Record
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.routing.get
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Requests at the edges of what the server accepts. */
class ServerEdgesTest {
    @TempDir
    lateinit var dir: File

    private suspend fun Running.add(title: String = "Water plants"): Entry =
        send("/api/entries", draft(title)).body()

    private suspend fun Running.fetch(path: String) = client.get(path) { bearerAuth(token) }

    private suspend fun Running.remove(path: String) = client.delete(path) { bearerAuth(token) }

    @Test
    fun `an item that is unknown or deleted is not found`() =
        serve(dir) {
            val entry = add()
            assertEquals(HttpStatusCode.NotFound, fetch("/api/entries/unknown").status)
            assertEquals(HttpStatusCode.NoContent, remove("/api/entries/${entry.id}").status)
            assertEquals(HttpStatusCode.NotFound, fetch("/api/entries/${entry.id}").status)
        }

    @Test
    fun `an event has no pending date and shows its own`() =
        serve(dir) {
            val event: Entry =
                send("/api/entries", draft().copy(type = EntryType.EVENT, repeat = null)).body()
            val detail: EntryDetail = fetch("/api/entries/${event.id}").body()
            assertEquals(null, detail.pending)
            assertEquals(saturday, detail.formDate)
        }

    @Test
    fun `a key that names a deleted item does not bring it back`() =
        serve(dir) {
            val sameRequest = "6f1c1e0e-8a57-4f4b-9f59-1c2d3e4f5a6b"
            val add =
                suspend { send("/api/entries", draft()) { header("Idempotency-Key", sameRequest) } }
            val first: Entry = add().body()
            val again: Entry = add().body()
            assertEquals(first, again)
            assertEquals(HttpStatusCode.NoContent, remove("/api/entries/$sameRequest").status)
            assertEquals(HttpStatusCode.NotFound, add().status)
        }

    @Test
    fun `a mark sent again is answered as stored, and a changed one replaces it`() =
        serve(dir) {
            val entry = add()
            val path = "/api/entries/${entry.id}/records"
            val done = ResultRequest(saturday, Action.DONE, saturday)
            val first: Record = send(path, done).body()
            val repeated: Record = send(path, done).body()
            assertEquals(first, repeated)
            val skipped: Record = send(path, done.copy(action = Action.SKIPPED)).body()
            assertEquals(Action.SKIPPED, skipped.action)
            val nextWeek = saturday.plusWeeks(1)
            val next: Record = send(path, ResultRequest(nextWeek, Action.DONE, saturday)).body()
            assertEquals(nextWeek, next.dueDate)
            assertEquals(HttpStatusCode.NoContent, remove("$path/$nextWeek").status)
            assertEquals(HttpStatusCode.NoContent, remove("$path/$saturday").status)
            assertEquals(HttpStatusCode.NotFound, remove("$path/$saturday").status)
            assertEquals(HttpStatusCode.NotFound, remove("$path/2027-03-06").status)
            val marked: Record = send(path, done).body()
            assertFalse(marked.deleted)
        }

    @Test
    fun `the calendar needs both ends of a range of at most 400 days`() =
        serve(dir) {
            val ranges =
                mapOf(
                    "from=2027-01-02&today=2027-01-02" to HttpStatusCode.BadRequest,
                    "from=2027-01-02&to=2027-01-01&today=2027-01-02" to HttpStatusCode.BadRequest,
                    "from=2027-01-02&to=2028-02-07&today=2027-01-02" to HttpStatusCode.BadRequest,
                    "from=2027-01-02&to=2028-02-06&today=2027-01-02" to HttpStatusCode.OK,
                )
            assertEquals(
                ranges,
                ranges.mapValues { (query, _) -> fetch("/api/calendar?$query").status },
            )
        }

    @Test
    fun `a token sent in another form signs nothing in`() =
        serve(dir) {
            val other =
                client.get("/api/session") {
                    header(HttpHeaders.Authorization, "Digest realm=\"x\"")
                }
            assertEquals(HttpStatusCode.Unauthorized, other.status)
            assertEquals(HttpStatusCode.NoContent, client.post("/api/logout").status)
            val unknown = client.post("/api/logout") { bearerAuth("unknown") }
            assertEquals(HttpStatusCode.NoContent, unknown.status)
        }

    @Test
    fun `the list tells the phone from a browser and marks this session`() =
        serve(dir) {
            val phone =
                client.post("/api/login") {
                    contentType(ContentType.Application.Json)
                    header(HttpHeaders.UserAgent, "Dalvik/2.1.0 (Linux; U; Android 16)")
                    setBody(LoginRequest(PASSWORD))
                }
            val phoneToken = phone.body<LoginResponse>().token
            val list: List<SessionInfo> =
                client.get("/api/sessions") { bearerAuth(phoneToken) }.body()
            assertEquals(listOf(Device.APP), list.filter { it.current }.map { it.device })
            val end =
                client.delete("/api/sessions/unknown") {
                    bearerAuth(phoneToken)
                    contentType(ContentType.Application.Json)
                    setBody(LoginRequest(PASSWORD))
                }
            assertEquals(HttpStatusCode.NotFound, end.status)
        }

    @Test
    fun `an origin that is no address counts as another site`() =
        serve(dir) {
            val answer =
                client.post("/api/logout") { header(HttpHeaders.Origin, "http://[broken") }
            assertEquals(HttpStatusCode.Forbidden, answer.status)
        }
}

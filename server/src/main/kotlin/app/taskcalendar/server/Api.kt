@file:UseSerializers(LocalDateSerializer::class)

package app.taskcalendar.server

import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.LocalDateSerializer
import app.taskcalendar.core.Record
import app.taskcalendar.core.SyncRequest
import app.taskcalendar.core.calendarItems
import app.taskcalendar.core.checkSyncRequest
import app.taskcalendar.core.createEntry
import app.taskcalendar.core.deleteEntry
import app.taskcalendar.core.dueList
import app.taskcalendar.core.pendingDue
import app.taskcalendar.core.recordId
import app.taskcalendar.core.recordResult
import app.taskcalendar.core.undo
import app.taskcalendar.core.updateEntry
import io.ktor.http.Cookie
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.parseAuthorizationHeader
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

private const val SESSION_COOKIE = "session"
private const val MAX_RANGE_DAYS = 400L

@Serializable
data class LoginRequest(
    val password: String,
)

@Serializable
data class LoginResponse(
    val token: String,
)

@Serializable
data class ErrorResponse(
    val error: String,
)

@Serializable
data class ResultRequest(
    val dueDate: LocalDate,
    val action: Action,
    val actedDate: LocalDate,
    val remark: String = "",
)

@Serializable
data class EntryDetail(
    val entry: Entry,
    /** Next due date of a task, or null. */
    val pending: LocalDate?,
    /** The date to show in the editing form. */
    val formDate: LocalDate,
    /** History, newest first. */
    val records: List<Record>,
)

/** The token from the bearer header (phone) or the session cookie (web page). */
fun sessionHeader(call: ApplicationCall): HttpAuthHeader? =
    call.request.parseAuthorizationHeader()
        ?: call.request.cookies[SESSION_COOKIE]?.let { HttpAuthHeader.Single("Bearer", it) }

private fun ApplicationCall.date(name: String): LocalDate {
    val value = requireNotNull(request.queryParameters[name]) { "Missing $name" }
    return runCatching {
        LocalDate.parse(value)
    }.getOrElse { throw IllegalArgumentException("Invalid $name") }
}

private fun ApplicationCall.pathDate(name: String): LocalDate =
    runCatching {
        LocalDate.parse(parameters[name])
    }.getOrElse { throw IllegalArgumentException("Invalid $name") }

private fun Store.activeEntry(id: String?): Entry =
    id?.let { entry(it) }?.takeIf { !it.deleted } ?: throw NotFoundException()

private fun Store.detail(id: String?): EntryDetail {
    val entry = activeEntry(id)
    val records = recordsFor(entry.id).filter { !it.deleted }.sortedByDescending { it.dueDate }
    val pending = pendingDue(entry, records)
    return EntryDetail(entry, pending, pending ?: entry.date, records)
}

fun Route.api(
    store: Store,
    auth: Auth,
    clock: () -> Long,
) {
    get("/health") { call.respond(mapOf("status" to "ok")) }

    post("/login") {
        val client = call.request.origin.remoteHost
        if (auth.isBlocked(client)) {
            call
                .respond(
                    HttpStatusCode.TooManyRequests,
                    ErrorResponse("Too many attempts. Sign-in is blocked for 5 minutes."),
                )
            return@post
        }
        val request = call.receive<LoginRequest>()
        if (!auth.checkPassword(request.password, client)) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Wrong password"))
            return@post
        }
        val token = auth.issueToken()
        val secure =
            call.request.headers["X-Forwarded-Proto"] == "https" ||
                call.request.origin.scheme == "https"
        call.response.cookies.append(
            Cookie(
                SESSION_COOKIE,
                token,
                maxAge = 60 * 60 * 24 * 365,
                path = "/",
                httpOnly = true,
                secure = secure,
                extensions = mapOf("SameSite" to "Strict"),
            ),
        )
        call.respond(LoginResponse(token))
    }

    post("/logout") {
        call.response.cookies
            .append(Cookie(SESSION_COOKIE, "", maxAge = 0, path = "/", httpOnly = true))
        call.respond(HttpStatusCode.NoContent)
    }

    authenticate {
        get("/session") { call.respond(HttpStatusCode.NoContent) }

        get("/calendar") {
            val from = call.date("from")
            val to = call.date("to")
            require(ChronoUnit.DAYS.between(from, to) in 0..MAX_RANGE_DAYS) { "Invalid range" }
            call
                .respond(
                    calendarItems(store.entries(), store.records(), from, to, call.date("today")),
                )
        }

        get("/due") { call.respond(dueList(store.entries(), store.records(), call.date("today"))) }

        get("/entries/{id}") { call.respond(store.detail(call.parameters["id"])) }

        post("/entries") {
            val draft = call.receive<EntryDraft>()
            val entry = createEntry(UUID.randomUUID().toString(), draft, clock())
            store.save(entry)
            call.respond(HttpStatusCode.Created, entry)
        }

        put("/entries/{id}") {
            val draft = call.receive<EntryDraft>()
            val updated =
                store.locked {
                    val old = store.activeEntry(call.parameters["id"])
                    updateEntry(old, draft, store.recordsFor(old.id), clock()).also {
                        store.save(it)
                    }
                }
            call.respond(updated)
        }

        delete("/entries/{id}") {
            store.locked {
                store.save(deleteEntry(store.activeEntry(call.parameters["id"]), clock()))
            }
            call.respond(HttpStatusCode.NoContent)
        }

        post("/entries/{id}/records") {
            val request = call.receive<ResultRequest>()
            val record =
                store.locked {
                    val entry = store.activeEntry(call.parameters["id"])
                    recordResult(
                        entry,
                        store.recordsFor(entry.id),
                        request.dueDate,
                        request.action,
                        request.actedDate,
                        request.remark,
                        clock(),
                    ).also { store.save(it) }
                }
            call.respond(record)
        }

        delete("/entries/{id}/records/{dueDate}") {
            store.locked {
                val entry = store.activeEntry(call.parameters["id"])
                val record =
                    store
                        .record(recordId(entry.id, call.pathDate("dueDate")))
                        ?.takeIf { !it.deleted } ?: throw NotFoundException()
                store.save(undo(record, clock()))
            }
            call.respond(HttpStatusCode.NoContent)
        }

        post("/sync") {
            val request = call.receive<SyncRequest>()
            checkSyncRequest(request)
            call.respond(store.sync(request))
        }
    }
}

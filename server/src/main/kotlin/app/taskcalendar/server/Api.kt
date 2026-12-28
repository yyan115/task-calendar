@file:UseSerializers(LocalDateSerializer::class)

package app.taskcalendar.server

import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.LocalDateSerializer
import app.taskcalendar.core.Record
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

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

fun Route.api(
    store: Store,
    auth: Auth,
    clock: () -> Long,
) {
    get("/health") { call.respond(mapOf("status" to "ok")) }
    signInRoutes(auth)
    authenticate {
        get("/session") { call.respond(HttpStatusCode.NoContent) }
        calendarRoutes(store)
        entryRoutes(store, clock)
        resultRoutes(store, clock)
        syncRoute(store)
    }
}

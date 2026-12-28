package app.taskcalendar.server

import app.taskcalendar.core.SyncRequest
import app.taskcalendar.core.allEntries
import app.taskcalendar.core.allRecords
import app.taskcalendar.core.calendarItems
import app.taskcalendar.core.checkSyncRequest
import app.taskcalendar.core.dueList
import app.taskcalendar.core.exchange
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val MAX_RANGE_DAYS = 400L

private fun ApplicationCall.queryDate(name: String): LocalDate {
    val value = requireNotNull(request.queryParameters[name]) { "Missing $name" }
    return parseDate(value, name)
}

fun parseDate(
    value: String?,
    name: String,
): LocalDate =
    runCatching { LocalDate.parse(value) }
        .getOrElse { throw IllegalArgumentException("Invalid $name") }

/** The calendar between two dates and the list of what is due. */
fun Route.calendarRoutes(store: Store) {
    get("/calendar") {
        val from = call.queryDate("from")
        val to = call.queryDate("to")
        require(ChronoUnit.DAYS.between(from, to) in 0..MAX_RANGE_DAYS) { "Invalid range" }
        val today = call.queryDate("today")
        val items =
            store.locked {
                calendarItems(allEntries(), allRecords(), from, to, today)
            }
        call.respond(items)
    }

    get("/due") {
        val today = call.queryDate("today")
        call.respond(store.locked { dueList(allEntries(), allRecords(), today) })
    }
}

fun Route.syncRoute(store: Store) {
    post("/sync") {
        val request = call.receive<SyncRequest>()
        checkSyncRequest(request)
        call.respond(store.locked { exchange(request) })
    }
}

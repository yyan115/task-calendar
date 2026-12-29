package app.taskcalendar.server

import app.taskcalendar.core.Entry
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.Handling
import app.taskcalendar.core.Record
import app.taskcalendar.core.createEntry
import app.taskcalendar.core.deleteEntry
import app.taskcalendar.core.pendingDue
import app.taskcalendar.core.recordId
import app.taskcalendar.core.recordResult
import app.taskcalendar.core.undo
import app.taskcalendar.core.updateEntry
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.util.getOrFail
import java.util.UUID

private const val ENTRY = "/entries/{id}"

/** A client gives a new item a random key, so that sending it twice adds it once. */
private const val IDEMPOTENCY_KEY = "Idempotency-Key"

private fun ApplicationCall.entryId(): String = parameters.getOrFail("id")

private fun Store.activeEntry(id: String): Entry =
    entry(id)?.takeIf { !it.deleted } ?: throw NotFoundException()

private fun Store.detail(id: String): EntryDetail {
    val entry = activeEntry(id)
    val records = recordsFor(entry.id).filter { !it.deleted }.sortedByDescending { it.dueDate }
    val pending = pendingDue(entry, records)
    return EntryDetail(entry, pending, pending ?: entry.date, records)
}

/**
 * The item of [key], added from [draft] unless it is there. An item that was deleted stays
 * deleted, so a late request cannot bring it back.
 */
private fun Store.createOnce(
    key: String?,
    draft: EntryDraft,
    now: Long,
): Entry {
    val id = if (key == null) UUID.randomUUID().toString() else UUID.fromString(key).toString()
    val existing = entry(id)
    if (existing != null) {
        if (existing.deleted) throw NotFoundException()
        return existing
    }
    return createEntry(id, draft, now).also { save(it) }
}

private fun Store.change(
    id: String,
    draft: EntryDraft,
    now: Long,
): Entry {
    val old = activeEntry(id)
    return updateEntry(old, draft, recordsFor(old.id), now).also { save(it) }
}

private fun Record.handling() = Handling(action, actedDate, remark)

private fun Store.act(
    id: String,
    request: ResultRequest,
    now: Long,
): Record {
    val entry = activeEntry(id)
    val history = recordsFor(entry.id)
    val handling = Handling(request.action, request.actedDate, request.remark)
    // A request that is sent again finds its record as it left it.
    val stored = history.find { it.dueDate == request.dueDate && !it.deleted }
    if (stored != null && stored.handling() == handling) return stored
    return recordResult(entry, history, request.dueDate, handling, now).also { save(it) }
}

private fun Store.undoResult(
    id: String,
    dueDate: String?,
    now: Long,
) {
    val entry = activeEntry(id)
    val key = recordId(entry.id, parseDate(dueDate, "dueDate"))
    val stored = record(key)?.takeIf { !it.deleted } ?: throw NotFoundException()
    save(undo(stored, now))
}

fun Route.entryRoutes(
    store: Store,
    clock: () -> Long,
) {
    get(ENTRY) { call.respond(store.locked { detail(call.entryId()) }) }

    post("/entries") {
        val draft = call.receive<EntryDraft>()
        val key = call.request.headers[IDEMPOTENCY_KEY]
        val entry = store.locked { createOnce(key, draft, clock()) }
        call.respond(HttpStatusCode.Created, entry)
    }

    put(ENTRY) {
        val draft = call.receive<EntryDraft>()
        call.respond(store.locked { change(call.entryId(), draft, clock()) })
    }

    delete(ENTRY) {
        store.locked { save(deleteEntry(activeEntry(call.entryId()), clock())) }
        call.respond(HttpStatusCode.NoContent)
    }
}

/** Marks occurrences done or skipped, and takes that back. */
fun Route.resultRoutes(
    store: Store,
    clock: () -> Long,
) {
    post("$ENTRY/records") {
        val request = call.receive<ResultRequest>()
        call.respond(store.locked { act(call.entryId(), request, clock()) })
    }

    delete("$ENTRY/records/{dueDate}") {
        store.locked { undoResult(call.entryId(), call.parameters["dueDate"], clock()) }
        call.respond(HttpStatusCode.NoContent)
    }
}

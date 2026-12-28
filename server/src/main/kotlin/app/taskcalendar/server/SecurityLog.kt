package app.taskcalendar.server

import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import org.slf4j.LoggerFactory

private const val MOST_CHARACTERS = 200

/** Text from outside, made safe to write: one line of printable characters, of limited length. */
internal fun printable(text: String): String =
    text.take(MOST_CHARACTERS).map { if (it.isISOControl()) ' ' else it }.joinToString("")

/** The events that matter for security: who did what, and what was refused. */
object SecurityLog {
    private val log = LoggerFactory.getLogger("security")

    fun event(
        call: ApplicationCall,
        what: String,
    ) = log.info("client={} event={}", printable(call.peer.client), printable(what))

    fun refused(
        call: ApplicationCall,
        why: String,
    ) = log.warn(
        "client={} event=refused method={} path={} reason={}",
        printable(call.peer.client),
        printable(call.request.httpMethod.value),
        printable(call.request.path()),
        printable(why),
    )
}

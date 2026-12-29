package app.taskcalendar.server

import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.ResponseSent
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import org.slf4j.LoggerFactory

private val requests = LoggerFactory.getLogger("requests")

/**
 * Writes each request when it arrives and when it is answered, at the level DEBUG. A request that
 * was received and never answered can then be told from one that never arrived.
 */
val RequestLog =
    createApplicationPlugin("RequestLog") {
        onCall { call ->
            val method = printable(call.request.httpMethod.value)
            requests.debug("received {} {}", method, printable(call.request.path()))
        }
        on(ResponseSent) { call ->
            val path = printable(call.request.path())
            requests.debug("answered {} with {}", path, call.response.status())
        }
    }

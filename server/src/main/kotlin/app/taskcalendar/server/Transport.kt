package app.taskcalendar.server

import app.taskcalendar.core.isLocalAddress
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.plugins.origin
import io.ktor.server.response.respond
import java.net.InetAddress

/**
 * Plain HTTP is for the local network. A client elsewhere must come over HTTPS, which a reverse
 * proxy in front of the server reports in X-Forwarded-Proto.
 */
fun isTransportAllowed(
    scheme: String,
    forwardedProto: String?,
    remoteAddress: String,
): Boolean =
    scheme == "https" ||
        forwardedProto == "https" ||
        isLocalAddress(InetAddress.getByName(remoteAddress))

val SecureTransport =
    createApplicationPlugin("SecureTransport") {
        onCall { call ->
            val origin = call.request.origin
            val forwarded = call.request.headers["X-Forwarded-Proto"]
            if (!isTransportAllowed(origin.scheme, forwarded, origin.remoteAddress)) {
                call.respond(
                    HttpStatusCode.Forbidden,
                    ErrorResponse("Use HTTPS from outside the local network"),
                )
            }
        }
    }

package app.taskcalendar.server

import app.taskcalendar.core.isLocalAddress
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.plugins.origin
import io.ktor.server.response.respond
import java.net.InetAddress

/**
 * Who sent a request and how. A reverse proxy in front of the server is on the local network, and
 * reports the client and its scheme in the X-Forwarded headers. From any other peer those headers
 * are ignored, because a client can write what it likes in them.
 */
data class Peer(
    val address: String,
    val scheme: String,
    val forwardedFor: String? = null,
    val forwardedProto: String? = null,
) {
    private val viaProxy = isLocalAddress(InetAddress.getByName(address))

    /** The client that the request is counted and logged under. */
    val client: String
        get() {
            val reported = forwardedFor
            return if (viaProxy && reported != null) {
                reported.substringAfterLast(',').trim()
            } else {
                address
            }
        }

    val isSecure: Boolean get() = scheme == "https" || (viaProxy && forwardedProto == "https")

    /** Plain HTTP is for the local network. A client elsewhere must come over HTTPS. */
    val isAllowed: Boolean get() = viaProxy || isSecure
}

val ApplicationCall.peer: Peer
    get() =
        Peer(
            address = request.origin.remoteAddress,
            scheme = request.origin.scheme,
            forwardedFor = request.headers["X-Forwarded-For"],
            forwardedProto = request.headers["X-Forwarded-Proto"],
        )

val SecureTransport =
    createApplicationPlugin("SecureTransport") {
        onCall { call ->
            if (!call.peer.isAllowed) {
                SecurityLog.refused(call, "plain HTTP from outside the local network")
                call.respond(
                    HttpStatusCode.Forbidden,
                    ErrorResponse("Use HTTPS from outside the local network"),
                )
            }
        }
    }

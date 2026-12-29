package app.taskcalendar.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

private val METHODS =
    setOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Post, HttpMethod.Put, HttpMethod.Delete)
private val READING = setOf(HttpMethod.Get, HttpMethod.Head)

private suspend fun ApplicationCall.refuse(
    status: HttpStatusCode,
    why: String,
) {
    SecurityLog.refused(this, why)
    respond(status, ErrorResponse(why))
}

/** Whether a browser says that another site sent this request. */
private fun ApplicationCall.isFromElsewhere(): Boolean {
    val site = request.headers["Sec-Fetch-Site"]
    if (site != null) return site != "same-origin" && site != "none"
    val origin = request.headers[HttpHeaders.Origin] ?: return false
    val host = request.headers[HttpHeaders.Host]
    val authority = runCatching { URI(origin).rawAuthority }.getOrNull()
    return authority == null || authority != host
}

private fun ApplicationCall.problem(): Pair<HttpStatusCode, String>? {
    val method = request.httpMethod
    return when {
        method !in METHODS -> {
            HttpStatusCode.MethodNotAllowed to "Method not allowed"
        }

        // A browser adds the cookie by itself, so another site must not be able to use it.
        method !in READING && isFromElsewhere() -> {
            HttpStatusCode.Forbidden to "Request from another site"
        }

        request.queryParameters.entries().any { it.value.size > 1 } -> {
            HttpStatusCode.BadRequest to "A parameter is given twice"
        }

        else -> {
            null
        }
    }
}

/** Refuses requests that no client of the server sends. */
val Guards =
    createApplicationPlugin("Guards") {
        onCall { call -> call.problem()?.let { (status, why) -> call.refuse(status, why) } }
    }

/** How many requests a client may send at once, and how fast the allowance comes back. */
class RateLimitConfig {
    var burst = DEFAULT_BURST
    var perSecond = DEFAULT_PER_SECOND
    var mostClients = MOST_CLIENTS
    var clock: () -> Long = System::currentTimeMillis

    private companion object {
        const val DEFAULT_BURST = 1200
        const val DEFAULT_PER_SECOND = 20
    }
}

private const val MILLIS_PER_SECOND = 1000.0
private const val MOST_CLIENTS = 10_000

private class Allowance(
    var left: Double,
    var at: Long,
)

/** A token bucket for each client. The health check is never limited. */
val RateLimit =
    createApplicationPlugin("RateLimit", ::RateLimitConfig) {
        val config = pluginConfig
        val allowances = ConcurrentHashMap<String, Allowance>()
        onCall { call ->
            if (call.request.path() == "/api/health") return@onCall
            val now = config.clock()
            // Forgetting every client is better than keeping an unlimited number of them.
            if (allowances.size > config.mostClients) allowances.clear()
            val allowed =
                allowances
                    .getOrPut(call.peer.client) { Allowance(config.burst.toDouble(), now) }
                    .let { allowance ->
                        synchronized(allowance) {
                            val back =
                                (now - allowance.at) / MILLIS_PER_SECOND * config.perSecond
                            allowance.left =
                                minOf(config.burst.toDouble(), allowance.left + back)
                            allowance.at = now
                            (allowance.left >= 1).also { if (it) allowance.left -= 1 }
                        }
                    }
            if (!allowed) call.refuse(HttpStatusCode.TooManyRequests, "Too many requests")
        }
    }

package app.taskcalendar.server

import io.ktor.http.HttpHeaders
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.request.path
import io.ktor.server.response.header

private const val PAGE_POLICY =
    "default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'none'; " +
        "form-action 'self'; frame-ancestors 'none'"

/** An answer of the API is data. Opened as a page, it may do nothing. */
private const val DATA_POLICY = "default-src 'none'; frame-ancestors 'none'; sandbox"

private const val TRANSPORT_POLICY = "max-age=31536000; includeSubDomains"

val SecurityHeaders =
    createApplicationPlugin("SecurityHeaders") {
        onCall { call ->
            val data = call.request.path().startsWith("/api/")
            val response = call.response
            response.header("Content-Security-Policy", if (data) DATA_POLICY else PAGE_POLICY)
            response.header("X-Content-Type-Options", "nosniff")
            response.header("Referrer-Policy", "no-referrer")
            response.header("Cross-Origin-Opener-Policy", "same-origin")
            response.header("Cross-Origin-Resource-Policy", "same-origin")
            if (data) response.header(HttpHeaders.CacheControl, "no-store")
            // A browser ignores this over plain HTTP, and keeps to HTTPS once it has seen it.
            if (call.peer.isSecure) {
                response.header(HttpHeaders.StrictTransportSecurity, TRANSPORT_POLICY)
            }
        }
    }

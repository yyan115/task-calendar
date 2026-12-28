package app.taskcalendar.server

import io.ktor.http.Cookie
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.parseAuthorizationHeader
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post

private const val SESSION_COOKIE = "session"

/** The token from the bearer header (phone) or the session cookie (web page). */
fun sessionHeader(call: ApplicationCall): HttpAuthHeader? =
    call.request.parseAuthorizationHeader()
        ?: call.request.cookies[SESSION_COOKIE]?.let { HttpAuthHeader.Single("Bearer", it) }

private fun ApplicationCall.isSecure(): Boolean =
    request.headers["X-Forwarded-Proto"] == "https" || request.origin.scheme == "https"

private fun sessionCookie(
    token: String,
    secure: Boolean,
) = Cookie(
    SESSION_COOKIE,
    token,
    maxAge = SESSION_LIFETIME.inWholeSeconds.toInt(),
    path = "/",
    httpOnly = true,
    secure = secure,
    extensions = mapOf("SameSite" to "Strict"),
)

private suspend fun ApplicationCall.signIn(auth: Auth) {
    val client = request.origin.remoteHost
    if (auth.isBlocked(client)) {
        val minutes = FAILURE_WINDOW.inWholeMinutes
        val message = "Too many attempts. Sign-in is blocked for $minutes minutes."
        respond(HttpStatusCode.TooManyRequests, ErrorResponse(message))
        return
    }
    if (!auth.checkPassword(receive<LoginRequest>().password, client)) {
        respond(HttpStatusCode.Unauthorized, ErrorResponse("Wrong password"))
        return
    }
    val token = auth.issueToken()
    response.cookies.append(sessionCookie(token, isSecure()))
    respond(LoginResponse(token))
}

fun Route.signInRoutes(auth: Auth) {
    post("/login") { call.signIn(auth) }

    post("/logout") {
        call.response.cookies
            .append(Cookie(SESSION_COOKIE, "", maxAge = 0, path = "/", httpOnly = true))
        call.respond(HttpStatusCode.NoContent)
    }
}

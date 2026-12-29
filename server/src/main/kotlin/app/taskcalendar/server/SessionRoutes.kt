package app.taskcalendar.server

import io.ktor.http.Cookie
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.parseAuthorizationHeader
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.util.getOrFail
import io.ktor.util.AttributeKey
import kotlinx.serialization.Serializable

/** The session that signed a request in. */
internal val SESSION_ID = AttributeKey<String>("sessionId")

private const val SESSION_COOKIE = "session"

/** Over HTTPS the browser holds the cookie to this host and to HTTPS. */
private const val SECURE_COOKIE = "__Host-session"

/** The token from the bearer header (phone) or the session cookie (web page). */
fun sessionHeader(call: ApplicationCall): HttpAuthHeader? {
    val cookies = call.request.cookies
    return call.request.parseAuthorizationHeader()
        ?: (cookies[SECURE_COOKIE] ?: cookies[SESSION_COOKIE])
            ?.let { HttpAuthHeader.Single("Bearer", it) }
}

private fun ApplicationCall.token(): String? = (sessionHeader(this) as? HttpAuthHeader.Single)?.blob

private fun sessionCookie(
    token: String,
    secure: Boolean,
    maxAge: Int,
) = Cookie(
    name = if (secure) SECURE_COOKIE else SESSION_COOKIE,
    value = token,
    maxAge = maxAge,
    path = "/",
    httpOnly = true,
    secure = secure,
    extensions = mapOf("SameSite" to "Strict"),
)

/** The app of the phone sends the name of Android's HTTP library. Anything else is a browser. */
private fun ApplicationCall.device(): Device {
    val agent = "${request.headers[HttpHeaders.UserAgent]}"
    return if (agent.startsWith("Dalvik/")) Device.APP else Device.BROWSER
}

private suspend fun ApplicationCall.signIn(auth: Auth) {
    val client = peer.client
    if (auth.isBlocked(client)) {
        val minutes = FAILURE_WINDOW.inWholeMinutes
        val message = "Too many attempts. Sign-in is blocked for $minutes minutes."
        SecurityLog.refused(this, "sign in blocked")
        respond(HttpStatusCode.TooManyRequests, ErrorResponse(message))
        return
    }
    if (!auth.checkPassword(receive<LoginRequest>().password, client)) {
        SecurityLog.refused(this, "wrong password")
        respond(HttpStatusCode.Unauthorized, ErrorResponse("Wrong password"))
        return
    }
    val token = auth.signIn(client, device())
    SecurityLog.event(this, "signed in")
    val maxAge = SESSION_LIFETIME.inWholeSeconds.toInt()
    response.cookies.append(sessionCookie(token, peer.isSecure, maxAge))
    respond(LoginResponse(token))
}

private suspend fun ApplicationCall.signOut(auth: Auth) {
    token()?.let(auth::signOut)
    SecurityLog.event(this, "signed out")
    response.cookies.append(sessionCookie("", peer.isSecure, 0))
    // The browser forgets what it holds of the page.
    response.header("Clear-Site-Data", """"cache", "cookies"""")
    respond(HttpStatusCode.NoContent)
}

fun Route.signInRoutes(auth: Auth) {
    post("/login") { call.signIn(auth) }

    post("/logout") { call.signOut(auth) }
}

/** A signed in device or browser, as the list of them shows it. */
@Serializable
data class SessionInfo(
    val id: String,
    val client: String,
    val device: Device,
    val created: Long,
    val used: Long,
    val current: Boolean,
)

private suspend fun ApplicationCall.endSession(auth: Auth) {
    val id = parameters.getOrFail("id")
    // Ending the session of another device asks for the password again.
    if (!auth.checkPassword(receive<LoginRequest>().password, peer.client)) {
        SecurityLog.refused(this, "wrong password")
        respond(HttpStatusCode.Forbidden, ErrorResponse("Wrong password"))
        return
    }
    if (!auth.end(id)) {
        respond(HttpStatusCode.NotFound, ErrorResponse("Not found"))
        return
    }
    SecurityLog.event(this, "ended session $id")
    respond(HttpStatusCode.NoContent)
}

/** The signed in devices, which can be seen and signed out. */
fun Route.sessionRoutes(auth: Auth) {
    get("/session") { call.respond(HttpStatusCode.NoContent) }

    get("/sessions") {
        val current = call.attributes[SESSION_ID]
        val list =
            auth.active().map {
                SessionInfo(
                    id = it.id,
                    client = it.client,
                    device = it.device,
                    created = it.created,
                    used = it.used,
                    current = it.id == current,
                )
            }
        call.respond(list)
    }

    delete("/sessions/{id}") { call.endSession(auth) }
}

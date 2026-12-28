package app.taskcalendar.server

import app.taskcalendar.core.AppJson
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.bearer
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.http.content.staticFiles
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import java.io.File

private const val DEFAULT_PORT = 8080

fun Application.taskCalendar(
    store: Store,
    auth: Auth,
    webDir: File? = null,
    clock: () -> Long = System::currentTimeMillis,
) {
    install(SecureTransport)
    install(ContentNegotiation) { json(AppJson) }
    install(Authentication) {
        bearer {
            authHeader(::sessionHeader)
            authenticate { credential ->
                if (auth.verify(credential.token)) UserIdPrincipal("user") else null
            }
        }
    }
    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call
                .respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(cause.message ?: "Invalid request"),
                )
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid request"))
        }
        exception<NotFoundException> { call, _ ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse("Not found"))
        }
        exception<Throwable> { call, cause ->
            call.application.log.error("Request failed", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Server error"))
        }
    }
    routing {
        route("/api") { api(store, auth, clock) }
        if (webDir != null) {
            staticFiles("/", webDir) { default("index.html") }
        }
    }
}

fun main() {
    val password =
        System.getenv("APP_PASSWORD")?.takeIf { it.isNotBlank() }
            ?: error("APP_PASSWORD must be set")
    val port = System.getenv("PORT")?.toInt() ?: DEFAULT_PORT
    val dataDir = File(System.getenv("DATA_DIR") ?: "data").apply { mkdirs() }
    val webDir = System.getenv("WEB_DIR")?.let(::File)
    val store = Store(File(dataDir, "task-calendar.db").path)
    Runtime.getRuntime().addShutdownHook(Thread { store.close() })
    val auth = Auth(password, store.secret)
    embeddedServer(CIO, port = port, host = "0.0.0.0") {
        taskCalendar(store, auth, webDir)
    }.start(wait = true)
}

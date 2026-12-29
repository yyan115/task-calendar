package app.taskcalendar.server

import app.taskcalendar.core.AppJson
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.bearer
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.http.content.staticFiles
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.plugins.statuspages.StatusPagesConfig
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import java.io.File
import java.nio.file.Files
import kotlin.time.Duration

private const val DEFAULT_PORT = 8080

/** A connection that sends nothing for this long is closed. */
private const val IDLE_SECONDS = 20

/** The least that a requirement on passwords accepts. */
private const val SHORTEST_PASSWORD = 8

/** Words that anyone who knows the application would try first. They do not count. */
private val CONTEXT_WORDS = listOf("task", "calendar", "yyan115")

/** A sync sends every item at most, which is far below this. Other requests carry one item. */
private const val SYNC_BYTES = 20L * 1024 * 1024
private const val REQUEST_BYTES = 64L * 1024

/** The kinds of file that the web page is built from. Nothing else in its folder is served. */
private val PAGE_FILES = setOf("css", "html", "ico", "js", "png", "svg", "webmanifest")

private suspend fun ApplicationCall.invalid(
    status: HttpStatusCode,
    message: String,
) {
    SecurityLog.refused(this, message)
    respond(status, ErrorResponse(message))
}

private fun StatusPagesConfig.errors() {
    exception<IllegalArgumentException> { call, cause ->
        call.invalid(HttpStatusCode.BadRequest, cause.message ?: "Invalid request")
    }
    exception<BadRequestException> { call, _ ->
        call.invalid(HttpStatusCode.BadRequest, "Invalid request")
    }
    exception<PayloadTooLargeException> { call, _ ->
        call.invalid(HttpStatusCode.PayloadTooLarge, "Request too large")
    }
    exception<NotFoundException> { call, _ ->
        call.respond(HttpStatusCode.NotFound, ErrorResponse("Not found"))
    }
    // The answer says nothing of the cause, which is in the log of the server.
    exception<Throwable> { call, cause ->
        call.application.log.error("Request failed", cause)
        call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Server error"))
    }
}

fun Application.taskCalendar(
    store: Store,
    auth: Auth,
    webDir: File? = null,
    clock: () -> Long = System::currentTimeMillis,
    deadline: Duration = REQUEST_DEADLINE,
) {
    intercept(io.ktor.server.application.ApplicationCallPipeline.Setup) {
        println("REQ ${java.time.Instant.now()} ${context.request.local.remotePort} ${context.request.local.uri}")
    }
    install(RequestDeadline) { limit = deadline }
    install(SecurityHeaders)
    install(SecureTransport)
    install(RateLimit) { this.clock = clock }
    install(Guards)
    install(RequestBodyLimit) {
        bodyLimit { if (it.request.path() == "/api/sync") SYNC_BYTES else REQUEST_BYTES }
    }
    install(ContentNegotiation) { json(AppJson) }
    install(Authentication) {
        bearer {
            authHeader(::sessionHeader)
            authenticate { credential ->
                val session = auth.verify(credential.token)
                if (session == null) SecurityLog.refused(this, "unknown or ended session")
                session?.let {
                    attributes.put(SESSION_ID, it.id)
                    UserIdPrincipal("user")
                }
            }
        }
    }
    install(StatusPages) {
        errors()
        // A sign in that fails is logged where it is checked.
        status(HttpStatusCode.Unauthorized) { call, _ ->
            if (call.request.path() != "/api/login") SecurityLog.refused(call, "not signed in")
        }
    }
    routing {
        route("/api") { api(store, auth, clock) }
        if (webDir != null) {
            staticFiles("/", webDir) {
                exclude { it.name.startsWith(".") || (it.isFile && it.extension !in PAGE_FILES) }
            }
        }
    }
}

/** The password from the environment. There is no default, and a short one is refused. */
fun requirePassword(value: String?): PasswordDigest {
    val password = requireNotNull(value?.takeIf { it.isNotBlank() }) { "APP_PASSWORD must be set" }
    val own = CONTEXT_WORDS.fold(password.lowercase()) { rest, word -> rest.replace(word, "") }
    require(own.length >= SHORTEST_PASSWORD) {
        val words = CONTEXT_WORDS.joinToString()
        "APP_PASSWORD needs $SHORTEST_PASSWORD characters or more besides the words $words"
    }
    return PasswordDigest.of(password)
}

/** Makes the folder of the database, which only the user of the server may open. */
fun privateFolder(folder: File): File {
    Files.createDirectories(folder.toPath())
    // Every right is taken from everyone and given back to the owner alone.
    val _ = folder.setReadable(false, false)
    val _ = folder.setReadable(true, true)
    val _ = folder.setWritable(false, false)
    val _ = folder.setWritable(true, true)
    val _ = folder.setExecutable(false, false)
    val _ = folder.setExecutable(true, true)
    return folder
}

/** The server on [port], which is picked by the system when it is zero. */
fun serverOf(
    port: Int,
    idleSeconds: Int = IDLE_SECONDS,
    module: Application.() -> Unit,
): EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration> =
    embeddedServer(
        CIO,
        configure = {
            connectionIdleTimeoutSeconds = idleSeconds
            connector {
                this.port = port
                host = "0.0.0.0"
            }
        },
        module = module,
    )

/** The server as the settings in [environment] describe it, not yet listening. */
fun configuredServer(
    environment: Map<String, String>,
): EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration> {
    val password = requirePassword(environment["APP_PASSWORD"])
    val port = environment["PORT"]?.toInt() ?: DEFAULT_PORT
    val dataDir = privateFolder(File(environment["DATA_DIR"] ?: "data"))
    val webDir = environment["WEB_DIR"]?.let(::File)
    val store = Store(File(dataDir, "task-calendar.db").path)
    Runtime.getRuntime().addShutdownHook(Thread { store.close() })
    val auth = Auth(password, store.secret, store.sessions)
    return serverOf(port) { taskCalendar(store, auth, webDir) }
}

fun main() {
    val _ = configuredServer(System.getenv()).start(wait = true)
}

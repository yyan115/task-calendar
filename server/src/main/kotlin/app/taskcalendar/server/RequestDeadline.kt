package app.taskcalendar.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.Hook
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.response.respond
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Long enough for a large sync over a slow link. */
internal val REQUEST_DEADLINE = 60.seconds

private typealias Around = suspend (ApplicationCall, suspend () -> Unit) -> Unit

/** Runs around the whole handling of a call. */
private object AroundCall : Hook<Around> {
    override fun install(
        pipeline: ApplicationCallPipeline,
        handler: Around,
    ) {
        pipeline.intercept(ApplicationCallPipeline.Setup) { handler(context) { proceed() } }
    }
}

class DeadlineConfig {
    var limit: Duration = REQUEST_DEADLINE
}

/** Gives up on a request that takes too long, such as one whose body never arrives. */
val RequestDeadline =
    createApplicationPlugin("RequestDeadline", ::DeadlineConfig) {
        val limit = pluginConfig.limit
        on(AroundCall) { call, proceed ->
            if (withTimeoutOrNull(limit) { proceed() } == null) {
                SecurityLog.refused(call, "request took too long")
                call.respond(HttpStatusCode.RequestTimeout, ErrorResponse("Request timeout"))
            }
        }
    }

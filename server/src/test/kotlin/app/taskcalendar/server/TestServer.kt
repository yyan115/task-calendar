package app.taskcalendar.server

import app.taskcalendar.core.AppJson
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

internal const val PASSWORD = "correct horse"

/** The day that the tests plan from, a Saturday. */
internal val saturday: LocalDate = LocalDate.parse("2027-01-02")

internal fun draft(title: String = "Water plants") =
    EntryDraft(
        title = title,
        type = EntryType.TASK,
        date = saturday,
        repeat = Repeat(RepeatUnit.WEEK, 1),
        alertTime = LocalTime.NOON,
    )

/** A clock that a test moves. */
internal class TestClock(
    var now: Long = System.currentTimeMillis(),
) {
    fun read(): Long = now
}

/** A running application with its store, a client and a token that is signed in. */
internal class Running(
    val store: Store,
    val auth: Auth,
    val clock: TestClock,
    val client: HttpClient,
) {
    val token: String by lazy { auth.signIn("test") }

    suspend fun send(
        path: String,
        body: Any,
        block: HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse =
        client.post(path) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(body)
            block()
        }

    suspend fun signIn(password: String = PASSWORD): HttpResponse =
        client.post("/api/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(password))
        }
}

/** Runs [block] [count] times at once. */
internal suspend fun <T> inParallel(
    count: Int,
    block: suspend () -> T,
): List<T> = coroutineScope { List(count) { async { block() } }.awaitAll() }

/** Runs [block] against the application with a database in [folder]. */
internal fun serve(
    folder: File,
    webDir: File? = null,
    block: suspend Running.() -> Unit,
) {
    Store(File(folder, "test.db").path).use { store ->
        testApplication {
            val clock = TestClock()
            val auth = Auth(PasswordDigest.of(PASSWORD), store.secret, store.sessions, clock::read)
            application { taskCalendar(store, auth, webDir, clock::read) }
            val client = createClient { install(ContentNegotiation) { json(AppJson) } }
            Running(store, auth, clock, client).block()
        }
    }
}

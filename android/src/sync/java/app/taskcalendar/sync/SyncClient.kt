package app.taskcalendar.sync

import androidx.room.withTransaction
import app.taskcalendar.core.AppJson
import app.taskcalendar.core.Entry
import app.taskcalendar.core.InsecureAddressException
import app.taskcalendar.core.Record
import app.taskcalendar.core.SyncRequest
import app.taskcalendar.core.SyncResponse
import app.taskcalendar.core.serverReplacesLocal
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.data.EntryRow
import app.taskcalendar.data.RecordRow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection

/** The server's answer to too many wrong passwords, which HttpURLConnection has no name for. */
private const val HTTP_TOO_MANY_REQUESTS = 429

sealed interface SyncResult {
    data object Done : SyncResult

    data object NotSignedIn : SyncResult

    data class Failed(
        val error: SyncError,
    ) : SyncResult
}

/** What asking for a token gave. */
internal sealed interface SignIn {
    class Token(
        val value: String,
    ) : SignIn

    class Refused(
        val error: SyncError,
    ) : SignIn
}

/** Adds https when no scheme is typed and removes a trailing slash. */
fun normalizeUrl(input: String): String {
    val text = input.trim().trimEnd('/')
    return if (text.isEmpty() || "://" in text) text else "https://$text"
}

/** Runs a request, and turns why it could not be made into the error that is shown. */
internal inline fun <T> attempt(
    invalid: SyncError,
    failed: (SyncError) -> T,
    request: () -> T,
): T =
    try {
        request()
    } catch (_: InsecureAddressException) {
        failed(SyncError.InsecureAddress)
    } catch (_: IOException) {
        failed(SyncError.Unreachable)
    } catch (_: IllegalArgumentException) {
        failed(invalid)
    }

private fun tokenIn(body: String): String? =
    runCatching {
        AppJson
            .parseToJsonElement(body)
            .jsonObject
            .getValue("token")
            .jsonPrimitive.content
    }.getOrNull()

internal suspend fun requestToken(
    url: String,
    password: String,
): SignIn {
    val body = buildJsonObject { put("password", password) }.toString()
    val response = post("$url/api/login", null, body)
    return when (response.code) {
        HttpURLConnection.HTTP_OK -> {
            tokenIn(response.body)?.let(SignIn::Token) ?: SignIn.Refused(SyncError.WrongServer)
        }

        HttpURLConnection.HTTP_UNAUTHORIZED -> {
            SignIn.Refused(SyncError.WrongPassword)
        }

        HTTP_TOO_MANY_REQUESTS -> {
            SignIn.Refused(SyncError.TooManyAttempts)
        }

        else -> {
            SignIn.Refused(SyncError.Server(response.code))
        }
    }
}

class SyncClient(
    private val database: AppDatabase,
    private val settings: SyncSettings,
) {
    private val entries = database.entryDao()
    private val records = database.recordDao()
    private val mutex = Mutex()

    /** Returns the error, or null on success. */
    suspend fun signIn(
        address: String,
        password: String,
    ): SyncError? =
        mutex.withLock {
            val url = normalizeUrl(address)
            if (url.isEmpty()) return@withLock SyncError.AddressRequired
            val answer =
                attempt<SignIn>(SyncError.InvalidAddress, SignIn::Refused) {
                    requestToken(url, password)
                }
            when (answer) {
                is SignIn.Token -> {
                    connect(url, answer.value)
                    null
                }

                is SignIn.Refused -> {
                    answer.error
                }
            }
        }

    suspend fun signOut() = mutex.withLock { settings.token = null }

    suspend fun sync(): SyncResult =
        mutex.withLock {
            val result =
                attempt<SyncResult>(SyncError.InvalidResponse, SyncResult::Failed) {
                    // A second round resends everything when the server reports it does not know
                    // this phone.
                    round() ?: round() ?: SyncResult.Failed(SyncError.Failed)
                }
            if (result is SyncResult.Failed) settings.recordError(result.error)
            result
        }

    private suspend fun connect(
        url: String,
        token: String,
    ) {
        if (url != settings.serverUrl) {
            // A different server has none of this phone's data yet.
            database.withTransaction { markAllUnsent() }
            settings.serverId = null
            settings.cursor = 0
        }
        settings.serverUrl = url
        settings.token = token
    }

    private suspend fun markAllUnsent() {
        entries.markAllDirty()
        records.markAllDirty()
    }

    /** One request. Returns null when another round is needed. */
    private suspend fun round(): SyncResult? {
        val token = settings.token ?: return SyncResult.NotSignedIn
        val sentEntries = entries.dirty().map { it.decode() }
        val sentRecords = records.dirty().map { it.decode() }
        val request = SyncRequest(settings.serverId, settings.cursor, sentEntries, sentRecords)
        val response =
            post(
                "${settings.serverUrl}/api/sync",
                token,
                AppJson.encodeToString(SyncRequest.serializer(), request),
            )
        if (response.code == HttpURLConnection.HTTP_UNAUTHORIZED) {
            settings.token = null
            settings.recordError(SyncError.SignInRequired)
            return SyncResult.NotSignedIn
        }
        if (response.code != HttpURLConnection.HTTP_OK) {
            return SyncResult.Failed(SyncError.Server(response.code))
        }
        val answer = AppJson.decodeFromString(SyncResponse.serializer(), response.body)
        apply(request, answer)
        settings.serverId = answer.serverId
        if (answer.reset) {
            settings.cursor = 0
            return null
        }
        settings.cursor = answer.cursor
        settings.recordSuccess(System.currentTimeMillis())
        return SyncResult.Done
    }

    private suspend fun apply(
        sent: SyncRequest,
        answer: SyncResponse,
    ) = database.withTransaction {
        // Marked first, so an older server copy cannot replace newer data on this phone.
        if (answer.reset) markAllUnsent()
        answer.entries.forEach { take(it) }
        answer.records.forEach { take(it) }
        if (!answer.reset) markSent(sent)
    }

    private suspend fun take(remote: Entry) {
        val local = entries.find(remote.id)
        val stored = local?.let { it.decode().updatedAt }
        val newer = serverReplacesLocal(remote.updatedAt, stored, local?.dirty == true)
        if (newer) entries.put(EntryRow.of(remote, dirty = false))
    }

    private suspend fun take(remote: Record) {
        val local = records.find(remote.id)
        val stored = local?.let { it.decode().updatedAt }
        val newer = serverReplacesLocal(remote.updatedAt, stored, local?.dirty == true)
        if (newer) records.put(RecordRow.of(remote, dirty = false))
    }

    /** A row edited while the request was in flight stays marked. */
    private suspend fun markSent(sent: SyncRequest) {
        sent.entries.forEach { entry ->
            entries
                .find(entry.id)
                ?.takeIf { it.dirty && it.decode().updatedAt == entry.updatedAt }
                ?.let { entries.put(it.copy(dirty = false)) }
        }
        sent.records.forEach { record ->
            records
                .find(record.id)
                ?.takeIf { it.dirty && it.decode().updatedAt == record.updatedAt }
                ?.let { records.put(it.copy(dirty = false)) }
        }
    }
}

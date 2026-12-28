package app.taskcalendar.sync

import androidx.room.withTransaction
import app.taskcalendar.core.AppJson
import app.taskcalendar.core.SyncRequest
import app.taskcalendar.core.SyncResponse
import app.taskcalendar.core.isLocalAddress
import app.taskcalendar.core.serverReplacesLocal
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.data.EntryRow
import app.taskcalendar.data.RecordRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

sealed interface SyncResult {
    data object Done : SyncResult

    data object NotSignedIn : SyncResult

    data class Failed(
        val error: SyncError,
    ) : SyncResult
}

private class HttpResult(
    val code: Int,
    val body: String,
)

/** The address asks for plain HTTP outside the local network. */
private class InsecureAddressException : IOException()

/** Refuses to send anything in the clear to a server that is not on the local network. */
internal fun checkTransport(url: URL) {
    if (url.protocol == "http" && !InetAddress.getAllByName(url.host).all(::isLocalAddress)) {
        throw InsecureAddressException()
    }
}

/** Adds https when no scheme is typed and removes a trailing slash. */
fun normalizeUrl(input: String): String {
    val text = input.trim().trimEnd('/')
    return if (text.isEmpty() || "://" in text) text else "https://$text"
}

class SyncClient(
    private val database: AppDatabase,
    private val settings: SyncSettings,
) {
    private val dao = database.dao()
    private val mutex = Mutex()

    /** Returns the error, or null on success. */
    suspend fun signIn(
        address: String,
        password: String,
    ): SyncError? =
        mutex.withLock {
            val url = normalizeUrl(address)
            if (url.isEmpty()) return@withLock SyncError.AddressRequired
            val response =
                try {
                    post(
                        "$url/api/login",
                        null,
                        buildJsonObject { put("password", password) }.toString(),
                    )
                } catch (error: InsecureAddressException) {
                    return@withLock SyncError.InsecureAddress
                } catch (error: IOException) {
                    return@withLock SyncError.Unreachable
                } catch (error: IllegalArgumentException) {
                    return@withLock SyncError.InvalidAddress
                }
            when (response.code) {
                200 -> {
                    val token =
                        runCatching {
                            AppJson
                                .parseToJsonElement(response.body)
                                .jsonObject
                                .getValue("token")
                                .jsonPrimitive.content
                        }.getOrNull() ?: return@withLock SyncError.WrongServer
                    if (url != settings.serverUrl) {
                        // A different server has none of this phone's data yet.
                        database.withTransaction {
                            dao.markEntriesDirty()
                            dao.markRecordsDirty()
                        }
                        settings.serverId = null
                        settings.cursor = 0
                    }
                    settings.serverUrl = url
                    settings.token = token
                    null
                }

                401 -> {
                    SyncError.WrongPassword
                }

                429 -> {
                    SyncError.TooManyAttempts
                }

                else -> {
                    SyncError.Server(response.code)
                }
            }
        }

    suspend fun signOut() = mutex.withLock { settings.token = null }

    suspend fun sync(): SyncResult =
        mutex.withLock {
            val result =
                try {
                    // A second round resends everything when the server reports it does not know this phone.
                    round() ?: round() ?: SyncResult.Failed(SyncError.Failed)
                } catch (error: InsecureAddressException) {
                    SyncResult.Failed(SyncError.InsecureAddress)
                } catch (error: IOException) {
                    SyncResult.Failed(SyncError.Unreachable)
                } catch (error: IllegalArgumentException) {
                    SyncResult.Failed(SyncError.InvalidResponse)
                }
            if (result is SyncResult.Failed) settings.recordError(result.error)
            result
        }

    /** One request. Returns null when another round is needed. */
    private suspend fun round(): SyncResult? {
        val token = settings.token ?: return SyncResult.NotSignedIn
        val sentEntries = dao.dirtyEntries().map { it.decode() }
        val sentRecords = dao.dirtyRecords().map { it.decode() }
        val request = SyncRequest(settings.serverId, settings.cursor, sentEntries, sentRecords)
        val response =
            post(
                "${settings.serverUrl}/api/sync",
                token,
                AppJson.encodeToString(SyncRequest.serializer(), request),
            )
        if (response.code == 401) {
            settings.token = null
            settings.recordError(SyncError.SignInRequired)
            return SyncResult.NotSignedIn
        }
        if (response.code != 200) return SyncResult.Failed(SyncError.Server(response.code))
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
        if (answer.reset) {
            dao.markEntriesDirty()
            dao.markRecordsDirty()
        }
        for (remote in answer.entries) {
            val local = dao.entry(remote.id)
            if (serverReplacesLocal(
                    remote.updatedAt,
                    local?.decode()?.updatedAt,
                    local?.dirty == true,
                )
            ) {
                dao.put(EntryRow.of(remote, dirty = false))
            }
        }
        for (remote in answer.records) {
            val local = dao.record(remote.id)
            if (serverReplacesLocal(
                    remote.updatedAt,
                    local?.decode()?.updatedAt,
                    local?.dirty == true,
                )
            ) {
                dao.put(RecordRow.of(remote, dirty = false))
            }
        }
        if (answer.reset) return@withTransaction
        // A row edited while the request was in flight stays marked.
        for (entry in sent.entries) {
            val local = dao.entry(entry.id) ?: continue
            if (local.dirty &&
                local.decode().updatedAt == entry.updatedAt
            ) {
                dao.put(local.copy(dirty = false))
            }
        }
        for (record in sent.records) {
            val local = dao.record(record.id) ?: continue
            if (local.dirty &&
                local.decode().updatedAt == record.updatedAt
            ) {
                dao.put(local.copy(dirty = false))
            }
        }
    }

    private suspend fun post(
        url: String,
        token: String?,
        body: String,
    ): HttpResult =
        withContext(Dispatchers.IO) {
            val target = URL(url)
            checkTransport(target)
            val connection =
                target.openConnection() as? HttpURLConnection
                    ?: throw IllegalArgumentException("Not an HTTP address")
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 10_000
                connection.readTimeout = 30_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
                connection.outputStream.use { it.write(body.toByteArray()) }
                val code = connection.responseCode
                val stream = if (code < 400) connection.inputStream else connection.errorStream
                HttpResult(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
            } finally {
                connection.disconnect()
            }
        }
}

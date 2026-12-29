package app.taskcalendar.core

import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val CONNECT_MILLIS = 10_000
private const val READ_MILLIS = 30_000
private const val TOTAL_MILLIS = 60_000L

/** How long one request may take. */
data class CallLimits(
    val connectMillis: Int = CONNECT_MILLIS,
    val readMillis: Int = READ_MILLIS,
    /** Everything together: name lookup, handshake, sending and reading. */
    val totalMillis: Long = TOTAL_MILLIS,
)

class HttpResult(
    val code: Int,
    val body: String,
)

/** The address asks for plain HTTP outside the local network. */
class InsecureAddressException : IOException()

/** Refuses to send anything in the clear to a server that is not on the local network. */
fun checkTransport(url: URL) {
    if (url.protocol == "http" && !InetAddress.getAllByName(url.host).all(::isLocalAddress)) {
        throw InsecureAddressException()
    }
}

private fun exchange(
    connection: HttpURLConnection,
    token: String?,
    body: ByteArray,
): HttpResult {
    connection.requestMethod = "POST"
    connection.doOutput = true
    // A body of a known length is streamed, so that no layer below sends it a second time.
    connection.setFixedLengthStreamingMode(body.size)
    connection.instanceFollowRedirects = false
    connection.setRequestProperty("Content-Type", "application/json")
    if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
    connection.outputStream.use { it.write(body) }
    val code = connection.responseCode
    val refused = code >= HttpURLConnection.HTTP_BAD_REQUEST
    val stream = if (refused) connection.errorStream else connection.inputStream
    return HttpResult(code, stream?.use { it.readBytes().decodeToString() }.orEmpty())
}

/**
 * Sends JSON with POST, once, and returns the answer whatever its status. The call gives up when
 * any of [limits] passes. Blocks the thread.
 */
fun postJson(
    address: String,
    token: String?,
    body: String,
    limits: CallLimits = CallLimits(),
): HttpResult {
    // Parsing the address and making the connection object touch no network.
    val target = URI.create(address).toURL()
    val connection =
        requireNotNull(target.openConnection() as? HttpURLConnection) { "Not an HTTP address" }
    connection.connectTimeout = limits.connectMillis
    connection.readTimeout = limits.readMillis
    val thread =
        Executors.newSingleThreadExecutor { task ->
            Thread(task, "sync-call").apply { isDaemon = true }
        }
    try {
        val answer =
            thread.submit<Result<HttpResult>> {
                runCatching {
                    checkTransport(target)
                    exchange(connection, token, body.toByteArray())
                }
            }
        return answer.get(limits.totalMillis, TimeUnit.MILLISECONDS).getOrThrow()
    } catch (late: TimeoutException) {
        throw SocketTimeoutException("No answer in ${limits.totalMillis} ms").apply {
            initCause(late)
        }
    } finally {
        connection.disconnect()
        val _ = thread.shutdownNow()
    }
}

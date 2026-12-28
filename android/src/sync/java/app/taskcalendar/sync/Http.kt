package app.taskcalendar.sync

import app.taskcalendar.core.isLocalAddress
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

private const val CONNECT_TIMEOUT_MILLIS = 10_000
private const val READ_TIMEOUT_MILLIS = 30_000

internal class HttpResult(
    val code: Int,
    val body: String,
)

/** The address asks for plain HTTP outside the local network. */
internal class InsecureAddressException : IOException()

/** Refuses to send anything in the clear to a server that is not on the local network. */
internal fun checkTransport(url: URL) {
    if (url.protocol == "http" && !InetAddress.getAllByName(url.host).all(::isLocalAddress)) {
        throw InsecureAddressException()
    }
}

/** Sends JSON and returns the answer, whatever its status. */
internal suspend fun post(
    url: String,
    token: String?,
    body: String,
    io: CoroutineDispatcher = Dispatchers.IO,
): HttpResult =
    withContext(io) {
        val target = URL(url)
        checkTransport(target)
        val connection =
            requireNotNull(target.openConnection() as? HttpURLConnection) { "Not an HTTP address" }
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
            connection.readTimeout = READ_TIMEOUT_MILLIS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            connection.outputStream.use { it.write(body.toByteArray()) }
            val code = connection.responseCode
            val refused = code >= HttpURLConnection.HTTP_BAD_REQUEST
            val stream = if (refused) connection.errorStream else connection.inputStream
            HttpResult(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            connection.disconnect()
        }
    }

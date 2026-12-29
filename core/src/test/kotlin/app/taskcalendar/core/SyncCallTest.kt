package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread

private const val CRLF = "\r\n"

/** Answers one request with [answer] and notes what it was sent. */
private class Answering(
    answer: List<String>,
) : AutoCloseable {
    private val socket = ServerSocket(0, 0, InetAddress.getLoopbackAddress())
    val head = ConcurrentLinkedQueue<String>()
    val address = "http://127.0.0.1:${socket.localPort}/api/sync"

    private val serving =
        thread(isDaemon = true) {
            val _ =
                runCatching {
                    socket.accept().use { peer ->
                        val lines = peer.getInputStream().bufferedReader()
                        generateSequence { lines.readLine() }
                            .takeWhile { it.isNotEmpty() }
                            .forEach(head::add)
                        // The body of two characters that the calls of these tests send.
                        val _ = lines.read(CharArray(2))
                        peer.getOutputStream().write(answer.joinToString(CRLF).toByteArray())
                        peer.shutdownOutput()
                        val _ = peer.getInputStream().read()
                    }
                }
        }

    override fun close() {
        socket.close()
        serving.join()
    }
}

/** One request to the server and its answer. */
class SyncCallTest {
    @Test
    fun `an answer comes back with its status and text`() {
        val answer = listOf("HTTP/1.1 200 OK", "Content-Length: 2", "", "{}")
        Answering(answer).use { server ->
            val result = postJson(server.address, "token", "{}")
            assertEquals(HttpURLConnection.HTTP_OK, result.code)
            assertEquals("{}", result.body)
            assertTrue("Authorization: Bearer token" in server.head)
        }
    }

    @Test
    fun `a refusal comes back with its text, without a token when there is none`() {
        val answer = listOf("HTTP/1.1 400 Bad Request", "Content-Length: 2", "", "no")
        Answering(answer).use { server ->
            val result = postJson(server.address, null, "{}")
            assertEquals(HttpURLConnection.HTTP_BAD_REQUEST, result.code)
            assertEquals("no", result.body)
            assertTrue(server.head.none { it.startsWith("Authorization") })
        }
    }

    @Test
    fun `a sign in that is refused keeps its status`() {
        // Java drops the text of a 401 to a body of a known length. The status is what counts.
        val answer = listOf("HTTP/1.1 401 Unauthorized", "Content-Length: 2", "", "no")
        Answering(answer).use { server ->
            val status = postJson(server.address, null, "{}").code
            assertEquals(HttpURLConnection.HTTP_UNAUTHORIZED, status)
        }
    }

    @Test
    fun `plain HTTP is not sent outside the local network`() {
        assertThrows(InsecureAddressException::class.java) {
            val _ = postJson("http://8.8.8.8/api/sync", null, "{}")
        }
    }

    @Test
    fun `an address that is not for HTTP is refused`() {
        assertThrows(IllegalArgumentException::class.java) {
            val _ = postJson("ftp://127.0.0.1/api/sync", null, "{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            val _ = postJson("not an address", null, "{}")
        }
    }

    @Test
    fun `a secured address is called without a look at the network`() {
        // Nothing listens on port 1, so the call fails once it tries to connect.
        assertThrows(java.io.IOException::class.java) {
            val _ = postJson("https://127.0.0.1:1/api/sync", null, "{}")
        }
    }
}

package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.system.measureTimeMillis
import kotlin.test.assertTrue

private const val WAIT_MILLIS = 5_000L
private const val SHORT_MILLIS = 300
private const val LONG_MILLIS = 5_000
private const val EARLY_MILLIS = 3_000L
private const val FILLERS = 4
private const val CRLF = "\r\n"

/** The seed leaves 419 of the quarter of the first wait that a phone may add. */
private const val SEED = 7_919L
private const val FIRST_SPREAD_WAIT_MILLIS = 15_419L

/** A server on this machine that serves its one connection with [serve]. */
private class OneCall(
    serve: (Socket) -> Unit,
) : AutoCloseable {
    private val socket = ServerSocket(0, 0, InetAddress.getLoopbackAddress())
    val address = "http://127.0.0.1:${socket.localPort}/api/sync"

    init {
        val _ =
            thread(isDaemon = true) {
                val _ = runCatching { socket.accept().use(serve) }
            }
    }

    override fun close() = socket.close()
}

private fun head(peer: Socket): List<String> {
    val lines = peer.getInputStream().bufferedReader()
    return generateSequence { lines.readLine() }.takeWhile { it.isNotEmpty() }.toList()
}

private fun answer(
    peer: Socket,
    vararg lines: String,
) {
    peer.getOutputStream().write(listOf(*lines, "", "").joinToString(CRLF).toByteArray())
}

/** What goes over the network, and how a call ends when the network does not answer. */
class SyncCallWireTest {
    @Test
    fun `a request is sent as JSON with POST`() {
        val sent = LinkedBlockingQueue<List<String>>()
        OneCall { peer ->
            sent.put(head(peer))
            answer(peer, "HTTP/1.1 200 OK", "Content-Length: 0")
        }.use { server ->
            val _ = postJson(server.address, null, "{}")
            val request = sent.poll(WAIT_MILLIS, TimeUnit.MILLISECONDS).orEmpty()
            assertEquals("POST /api/sync HTTP/1.1", request.first())
            assertTrue("Content-Type: application/json" in request)
        }
    }

    @Test
    fun `a redirect is not followed`() {
        OneCall { peer ->
            val _ = head(peer)
            answer(peer, "HTTP/1.1 302 Found", "Location: http://127.0.0.1:1/", "Content-Length: 0")
        }.use { server ->
            val status = postJson(server.address, null, "{}").code
            assertEquals(HttpURLConnection.HTTP_MOVED_TEMP, status)
        }
    }

    @Test
    fun `a server that does not accept ends the call at the connect limit`() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { full ->
            val waiting = fill(full)
            val address = "http://127.0.0.1:${full.localPort}/api/sync"
            val limits = CallLimits(SHORT_MILLIS, LONG_MILLIS, LONG_MILLIS.toLong())
            val elapsed =
                measureTimeMillis {
                    assertThrows(SocketTimeoutException::class.java) {
                        val _ = postJson(address, null, "{}", limits)
                    }
                }
            assertTrue(elapsed < EARLY_MILLIS, "$elapsed ms")
            close(waiting)
        }
    }

    /** Connects until the queue of a server that accepts nothing is full. */
    private fun fill(server: ServerSocket): List<Socket> =
        List(FILLERS) {
            Socket().also { socket ->
                val queued = InetSocketAddress(server.inetAddress, server.localPort)
                val _ = runCatching { socket.connect(queued, SHORT_MILLIS) }
            }
        }

    private fun close(sockets: List<Socket>) = sockets.forEach(Socket::close)

    @Test
    fun `a call that runs out of time drops its connection`() {
        val dropped = CountDownLatch(1)
        OneCall { peer ->
            val _ = head(peer)
            peer.getOutputStream().write("HTTP/1.1 200 OK$CRLF$CRLF".toByteArray())
            awaitDrop(peer, dropped)
        }.use { server ->
            val limits = CallLimits(LONG_MILLIS, LONG_MILLIS, SHORT_MILLIS.toLong())
            assertThrows(SocketTimeoutException::class.java) {
                val _ = postJson(server.address, null, "{}", limits)
            }
            assertTrue(dropped.await(WAIT_MILLIS, TimeUnit.MILLISECONDS))
        }
    }

    /** Reads until the caller closes its side. */
    private fun awaitDrop(
        peer: Socket,
        dropped: CountDownLatch,
    ) {
        try {
            val _ = peer.getInputStream().readBytes()
        } catch (_: IOException) {
            // A reset closes it too.
        }
        dropped.countDown()
    }

    @Test
    fun `a retry waits longer by the share of its seed`() {
        assertEquals(FIRST_SPREAD_WAIT_MILLIS, retryDelayMillis(1, null, SEED))
    }
}

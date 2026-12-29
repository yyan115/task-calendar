package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.system.measureTimeMillis
import kotlin.test.assertTrue

private const val SHORT_MILLIS = 300
private const val LONG_MILLIS = 5_000
private const val TOTAL_MILLIS = 1_000L
private const val DRIP_MILLIS = 100L
private const val MOST_ELAPSED_MILLIS = 4_000L
private const val SETTLE_MILLIS = 500L
private const val CRLF = "\r\n"

/** A server on this machine that does with each connection what [serve] says. */
private class Stub(
    serve: Stub.(Socket) -> Unit,
) : AutoCloseable {
    private val socket = ServerSocket(0, 0, InetAddress.getLoopbackAddress())
    val connections = AtomicInteger()
    val address = "http://127.0.0.1:${socket.localPort}/api/sync"

    /** Opens once the stub closes, which ends every wait of its connections. */
    val closed = CountDownLatch(1)

    /** Opens when a second connection arrives. */
    val repeated = CountDownLatch(2)

    init {
        val _ =
            thread(isDaemon = true) {
                val _ =
                    runCatching {
                        generateSequence { socket.accept() }.forEach { peer ->
                            val _ = connections.incrementAndGet()
                            repeated.countDown()
                            answer(peer, serve)
                        }
                    }
            }
    }

    private fun answer(
        peer: Socket,
        serve: Stub.(Socket) -> Unit,
    ) {
        val _ =
            thread(isDaemon = true) {
                val _ = runCatching { peer.use { serve(it) } }
            }
    }

    /** Waits, at most this long, for the stub to close. */
    fun pause(millis: Long) {
        val _ = closed.await(millis, TimeUnit.MILLISECONDS)
    }

    override fun close() {
        closed.countDown()
        socket.close()
    }
}

private fun readHead(peer: Socket) {
    val lines = peer.getInputStream().bufferedReader()
    val _ = generateSequence { lines.readLine() }.takeWhile { it.isNotEmpty() }.count()
}

/** Sends the start of an answer and then one byte now and then, without end. */
private fun Stub.drip(peer: Socket) {
    readHead(peer)
    val out = peer.getOutputStream()
    val head = listOf("HTTP/1.1 200 OK", "Content-Type: text/plain", "", "")
    out.write(head.joinToString(CRLF).toByteArray())
    // Bounded, far beyond the time that the caller gives.
    repeat(LONG_MILLIS) {
        out.write('.'.code)
        out.flush()
        pause(DRIP_MILLIS)
    }
}

/** How long a call waits for a server, and how often it asks. */
class SyncCallTimeoutTest {
    private val limits = CallLimits(SHORT_MILLIS, SHORT_MILLIS, LONG_MILLIS.toLong())

    @Test
    fun `a silent server ends the call after the read timeout`() {
        Stub { pause(LONG_MILLIS.toLong()) }.use { server ->
            assertThrows(SocketTimeoutException::class.java) {
                val _ = postJson(server.address, null, "{}", limits)
            }
        }
    }

    @Test
    fun `every call has timeouts without being asked`() {
        assertTrue(CallLimits().connectMillis > 0 && CallLimits().readMillis > 0)
    }

    @Test
    fun `the time limit covers the whole call`() {
        // Every read succeeds in time, so only the limit on the whole call can end it.
        Stub { drip(it) }.use { server ->
            val patient = CallLimits(LONG_MILLIS, LONG_MILLIS, TOTAL_MILLIS)
            val elapsed =
                measureTimeMillis {
                    assertThrows(SocketTimeoutException::class.java) {
                        val _ = postJson(server.address, null, "{}", patient)
                    }
                }
            assertTrue(elapsed < MOST_ELAPSED_MILLIS, "$elapsed ms")
        }
    }

    @Test
    fun `a dropped connection is not repeated by the layers below`() {
        Stub(serve = { readHead(it) }).use { server ->
            assertThrows(java.io.IOException::class.java) {
                val _ = postJson(server.address, null, "{}", limits)
            }
            assertTrue(!server.repeated.await(SETTLE_MILLIS, TimeUnit.MILLISECONDS))
            assertEquals(1, server.connections.get())
        }
    }
}

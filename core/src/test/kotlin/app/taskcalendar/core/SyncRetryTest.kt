package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.system.measureTimeMillis

private const val SHORT_MILLIS = 300
private const val LONG_MILLIS = 5_000
private const val TOTAL_MILLIS = 1_000L
private const val DRIP_MILLIS = 100L
private const val MOST_ELAPSED_MILLIS = 4_000L
private const val QUARTER_HOUR_MILLIS = 900_000L
private const val SETTLE_MILLIS = 500L
private const val CRLF = "\r\n"

/** A server on this machine that does with each connection what [serve] says. */
private class Stub(
    serve: (Socket) -> Unit,
) : AutoCloseable {
    private val socket = ServerSocket(0, 0, InetAddress.getLoopbackAddress())
    val connections = AtomicInteger()
    val address = "http://127.0.0.1:${socket.localPort}/api/sync"

    init {
        val _ =
            thread(isDaemon = true) {
                val _ =
                    runCatching {
                        generateSequence { socket.accept() }.forEach { peer ->
                            val _ = connections.incrementAndGet()
                            answer(peer, serve)
                        }
                    }
            }
    }

    private fun answer(
        peer: Socket,
        serve: (Socket) -> Unit,
    ) {
        val _ =
            thread(isDaemon = true) {
                val _ = runCatching { peer.use(serve) }
            }
    }

    override fun close() = socket.close()
}

private fun readHead(peer: Socket) {
    val lines = peer.getInputStream().bufferedReader()
    val _ = generateSequence { lines.readLine() }.takeWhile { it.isNotEmpty() }.count()
}

/** Sends the start of an answer and then one byte now and then, without end. */
private fun drip(peer: Socket) {
    readHead(peer)
    val out = peer.getOutputStream()
    val head = listOf("HTTP/1.1 200 OK", "Content-Type: text/plain", "", "")
    out.write(head.joinToString(CRLF).toByteArray())
    // Bounded, far beyond the time that the caller gives.
    repeat(LONG_MILLIS) {
        out.write('.'.code)
        out.flush()
        Thread.sleep(DRIP_MILLIS)
    }
}

class SyncRetryTest {
    private val limits = CallLimits(SHORT_MILLIS, SHORT_MILLIS, LONG_MILLIS.toLong())

    @Test
    fun everyCallHasTimeouts() {
        Stub { Thread.sleep(LONG_MILLIS.toLong()) }.use { server ->
            assertThrows(SocketTimeoutException::class.java) {
                val _ = postJson(server.address, null, "{}", limits)
            }
        }
        assertTrue(CallLimits().connectMillis > 0 && CallLimits().readMillis > 0)
    }

    @Test
    fun theTimeoutCoversTheWholeCall() {
        // Every read succeeds in time, so only the limit on the whole call can end it.
        Stub(::drip).use { server ->
            val patient = CallLimits(LONG_MILLIS, LONG_MILLIS, TOTAL_MILLIS)
            val elapsed =
                measureTimeMillis {
                    assertThrows(SocketTimeoutException::class.java) {
                        val _ = postJson(server.address, null, "{}", patient)
                    }
                }
            assertTrue("$elapsed ms", elapsed < MOST_ELAPSED_MILLIS)
        }
    }

    @Test
    fun onlyOneLayerRetries() {
        // A connection that drops before an answer must not be repeated by the layers below.
        Stub(::readHead).use { server ->
            assertThrows(java.io.IOException::class.java) {
                val _ = postJson(server.address, null, "{}", limits)
            }
            Thread.sleep(SETTLE_MILLIS)
            assertEquals(1, server.connections.get())
        }
    }

    @Test
    fun retriesBackOff() {
        val waits = (1..MOST_RETRIES).map { retryDelayMillis(it, null, 0) }
        val doubled = listOf(15_000L, 30_000L, 60_000L, 120_000L, 120_000L)
        assertEquals(doubled, waits)
    }

    @Test
    fun retriesStop() {
        assertNotNull(retryDelayMillis(MOST_RETRIES, null, 0))
        assertNull(retryDelayMillis(MOST_RETRIES + 1, null, 0))
    }

    @Test
    fun refusalsAreNotRetried() {
        val refused = listOf(400, 401, 403, 404, 405, 413)
        assertEquals(emptyList<Int>(), refused.filter { retryDelayMillis(1, it, 0) != null })
        val passing = listOf(408, 429, 500, 502, 503)
        assertEquals(emptyList<Int>(), passing.filter { retryDelayMillis(1, it, 0) == null })
    }

    @Test
    fun aRetryWaitsLongerByTheShareOfItsSeed() {
        // The seed leaves 419 of the quarter of the first wait that a phone may add.
        assertEquals(15_419L, retryDelayMillis(1, null, 7_919))
    }

    @Test
    fun periodicWorkIsSpread() {
        val seeds = listOf(Long.MIN_VALUE, -1L, 7_919L, Long.MAX_VALUE)
        val offsets = seeds.map { spreadMillis(it, QUARTER_HOUR_MILLIS) }
        assertTrue(offsets.all { it in 0 until QUARTER_HOUR_MILLIS })
        assertEquals(offsets, seeds.map { spreadMillis(it, QUARTER_HOUR_MILLIS) })
        assertNotEquals(offsets.first(), offsets.last())
        assertNotEquals(retryDelayMillis(1, null, 1), retryDelayMillis(1, null, 2))
    }
}

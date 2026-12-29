package app.taskcalendar

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * A server on this machine that answers each path as [answer] says, for faults that a real server
 * does not make.
 */
class Answering(
    private val answer: (path: String) -> Pair<Int, String>,
) : AutoCloseable {
    private val socket = ServerSocket(0, 0, InetAddress.getLoopbackAddress())
    val url = "http://127.0.0.1:${socket.localPort}"

    init {
        val _ =
            thread(isDaemon = true) {
                val _ = runCatching { generateSequence { socket.accept() }.forEach(::serve) }
            }
    }

    private fun serve(peer: Socket) {
        peer.use {
            val input = it.getInputStream().bufferedReader()
            val path = input.readLine().split(' ')[1]
            val length =
                generateSequence { input.readLine() }
                    .takeWhile(String::isNotEmpty)
                    .firstOrNull { line -> line.startsWith("Content-Length:", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.toInt() ?: 0
            val _ = input.skip(length.toLong())
            val (status, body) = answer(path)
            val bytes = body.toByteArray()
            val head =
                listOf(
                    "HTTP/1.1 $status Answer",
                    "Content-Length: ${bytes.size}",
                    "Connection: close",
                    "",
                    "",
                ).joinToString("\r\n")
            it.getOutputStream().write(head.toByteArray() + bytes)
        }
    }

    override fun close() = socket.close()
}

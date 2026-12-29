package app.taskcalendar.server

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.Socket
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.time.Duration.Companion.seconds

private const val IDLE_SECONDS = 1
private val deadline = 2.seconds

/** Longer than the server keeps an idle connection, so a close within it is the server's. */
private const val WAIT_MILLIS = 15_000
private const val LONG_HEADER = 100_000
private const val CRLF = "\r\n"

/** How the server treats connections and its files, checked against the real engine. */
class ConnectionSecurityTest {
    @TempDir
    lateinit var dir: File

    /** A request with its first line, headers of its own and a body. */
    private fun request(
        line: String,
        headers: List<String>,
        body: String = "",
    ): String {
        val common = listOf("$line HTTP/1.1", "Host: localhost", "Content-Type: application/json")
        return listOf(common, headers, listOf("", body)).flatten().joinToString(CRLF)
    }

    /**
     * Sends [request] and returns the first [lines] of the answer, or all of it until the server
     * closes the connection.
     */
    private fun exchange(
        request: String,
        lines: Int? = null,
    ): String =
        Store(File(dir, "test.db").path).use { store ->
            val auth = Auth(PasswordDigest.of(PASSWORD), store.secret, store.sessions)
            val server =
                serverOf(0, IDLE_SECONDS) { taskCalendar(store, auth, deadline = deadline) }
            server.start(wait = false)
            try {
                val port = runBlocking { server.engine.resolvedConnectors() }.first().port
                Socket("127.0.0.1", port).use { socket ->
                    socket.soTimeout = WAIT_MILLIS
                    socket.getOutputStream().write(request.toByteArray())
                    val input = socket.getInputStream()
                    if (lines == null) {
                        input.readBytes().decodeToString()
                    } else {
                        input.bufferedReader().useLines { it.take(lines).joinToString("\n") }
                    }
                }
            } finally {
                server.stop()
            }
        }

    private fun status(answer: String): String = answer.lineSequence().first()

    @Test
    fun `conflicting lengths are refused`() {
        val lengths = listOf("Content-Length: 2", "Content-Length: 40", "Connection: close")
        val answer = exchange(request("POST /api/login", lengths, "{}"))
        assertTrue(" 200 " !in status(answer), answer)
    }

    @Test
    fun `long values are refused`() {
        val long = listOf("X-Long: ${"a".repeat(LONG_HEADER)}", "Connection: close")
        val answer = exchange(request("GET /api/health", long))
        assertTrue(" 200 " !in status(answer), status(answer))
    }

    @Test
    fun `slow requests are cut off`() {
        // The body is announced and never sent.
        val announced = request("POST /api/login", listOf("Content-Length: 40"))
        val answer = exchange(announced, lines = 1)
        assertTrue(" 408 " in answer, answer)
    }

    @Test
    fun `the data folder is private to the server user`() {
        val folder = privateFolder(File(dir, "data"))
        val permissions = Files.getPosixFilePermissions(folder.toPath())
        assertEquals("rwx------", PosixFilePermissions.toString(permissions))
    }
}

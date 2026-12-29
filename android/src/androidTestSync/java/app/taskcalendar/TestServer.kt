package app.taskcalendar

import android.content.Context
import android.net.ConnectivityManager
import androidx.test.platform.app.InstrumentationRegistry
import java.net.HttpURLConnection
import java.net.URL

/** A network takes this long at most to come or go. */
private const val NETWORK_MILLIS = 60_000L

private const val PROBE_MILLIS = 2_000

private val arguments get() = InstrumentationRegistry.getArguments()

/** A server on the machine that hosts the emulator, started by the script that runs the tests. */
val testServerUrl: String
    get() = requireNotNull(arguments.getString("serverUrl")) { "No serverUrl argument" }

val testServerPassword: String
    get() = arguments.getString("serverPassword") ?: "test-password"

/** Takes the network of the device away, or gives it back. */
fun network(on: Boolean) {
    val state = if (on) "enable" else "disable"
    val _ = shell("svc wifi $state")
    val _ = shell("svc data $state")
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    waitFor("network $state", NETWORK_MILLIS) {
        Unit.takeIf { (manager.activeNetwork != null) == on }
    }
    // A network can be listed before it carries traffic.
    if (on) waitFor("the test server", NETWORK_MILLIS) { Unit.takeIf { serverAnswers() } }
}

private fun serverAnswers(): Boolean =
    runCatching {
        val connection = URL("$testServerUrl/api/session").openConnection() as HttpURLConnection
        connection.connectTimeout = PROBE_MILLIS
        connection.readTimeout = PROBE_MILLIS
        connection.responseCode
        connection.disconnect()
    }.isSuccess

/** The system runs background work on its own. */
fun runBackgroundWork() = Unit

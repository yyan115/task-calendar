package app.taskcalendar

import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.testing.WorkManagerTestInitHelper
import app.taskcalendar.server.configuredServer
import kotlinx.coroutines.runBlocking
import java.nio.file.Files

val testServerPassword: String get() = "test-password"

private const val STOP_MILLIS = 1_000L

/** The server of the project, run inside the unit test. It stands in for a network too. */
private object RunningServer {
    init {
        // Each Android that Robolectric loads has classes of its own, and the driver registers for
        // each of them.
        val _ = Class.forName("org.sqlite.JDBC")
    }

    private val data = Files.createTempDirectory("server").toFile()
    private var engine = start(0)

    val port: Int =
        runBlocking {
            engine
                .engine
                .resolvedConnectors()
                .first()
                .port
        }

    private var up = true

    private fun start(port: Int) =
        configuredServer(
            mapOf(
                "APP_PASSWORD" to testServerPassword,
                "DATA_DIR" to data.path,
                "PORT" to port.toString(),
            ),
        ).start(wait = false)

    fun set(on: Boolean) {
        if (on == up) return
        if (on) engine = start(port) else engine.stop(STOP_MILLIS, STOP_MILLIS)
        up = on
    }
}

val testServerUrl: String
    get() = "http://127.0.0.1:${RunningServer.port}"

/** Stops the server, or starts it again on the same port with the same data. */
fun network(on: Boolean) = RunningServer.set(on)

/** Meets the constraints of the work that waits, which the system does on a device. */
fun runBackgroundWork() {
    val driver = checkNotNull(WorkManagerTestInitHelper.getTestDriver(context))
    WorkManager
        .getInstance(context)
        .getWorkInfos(WorkQuery.fromStates(WorkInfo.State.ENQUEUED))
        .get()
        .forEach { driver.setAllConstraintsMet(it.id) }
}

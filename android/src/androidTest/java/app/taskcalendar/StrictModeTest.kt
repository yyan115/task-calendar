package app.taskcalendar

import android.os.StrictMode
import android.os.strictmode.Violation
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors

/** The calls of the app in a report, as opposed to those of the system and its libraries. */
private const val OWN = "at app.taskcalendar."

/** With StrictMode on, using the app reports no slow call on the main thread and no leak. */
@RunWith(AndroidJUnit4::class)
class StrictModeTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val found = ConcurrentLinkedQueue<Violation>()
    private val listener = Executors.newSingleThreadExecutor()

    private fun watch() =
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy
                    .Builder()
                    .detectAll()
                    .penaltyListener(listener) { found.add(it) }
                    .build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy
                    .Builder()
                    .detectActivityLeaks()
                    .detectLeakedClosableObjects()
                    .detectLeakedRegistrationObjects()
                    .detectLeakedSqlLiteObjects()
                    .penaltyListener(listener) { found.add(it) }
                    .build(),
            )
        }

    private fun stopWatching() =
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.LAX)
            StrictMode.setVmPolicy(StrictMode.VmPolicy.LAX)
        }

    /** Leaks are reported when the object is collected, so the test asks for a collection. */
    @Suppress("ExplicitGarbageCollectionCall")
    private fun collectGarbage() {
        Runtime.getRuntime().gc()
        Runtime.getRuntime().runFinalization()
    }

    @Test
    fun theScreensAreUsedWithoutViolations() {
        watch()
        try {
            app.add("Water plants", repeat = "Every week")
            app.openTab("SCHEDULE")
            app.awaitTag("schedule-list")
            app.clickTag("row-Water plants")
            app.awaitTag("detail")
            app.back()
            app.openTab("SETTINGS")
            app.awaitTag("settings")
            app.openTab("CALENDAR")
            app.activityRule.scenario.recreate()
            app.awaitTag("month-title")
            collectGarbage()
            app.settle()
        } finally {
            stopWatching()
        }
        listener.shutdown()
        val own = found.map { it.stackTraceToString() }.filter { OWN in it }
        assertEquals("", own.joinToString("\n\n"))
    }
}

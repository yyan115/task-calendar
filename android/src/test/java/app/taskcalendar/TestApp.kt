package app.taskcalendar

import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneOffset
import java.util.TimeZone

private const val STOP_MILLIS = 5_000L

/** The hour of the day in every unit test, as on the device tests. */
private const val TEST_HOUR = 10

/**
 * The app with WorkManager set up for tests, before anything schedules work. The tests run in the
 * time zone where it is morning now, so that no result depends on the time of day or passes
 * midnight. The date stays that of UTC, which the CI machines use.
 */
class TestApp : TaskCalendarApp() {
    override fun onCreate() {
        val hour = Instant.now().atZone(ZoneOffset.UTC).hour
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(TEST_HOUR - hour)))
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
        super.onCreate()
    }

    /** Each test has an app of its own, whose work must end before Android is taken down. */
    override fun onTerminate() {
        runBlocking {
            val _ =
                withTimeoutOrNull(STOP_MILLIS) {
                    container.scope.coroutineContext.job
                        .cancelAndJoin()
                }
        }
        super.onTerminate()
    }
}

package app.taskcalendar.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records the code that starting the app and its main screens run, to compile it ahead of time. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startingAndBrowsing() =
        rule.collect(packageName = APP, includeInStartupProfile = true) {
            openCalendar()
            turnPages()
            visitSchedule()
        }
}

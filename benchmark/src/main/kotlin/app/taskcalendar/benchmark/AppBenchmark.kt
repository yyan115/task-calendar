package app.taskcalendar.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val RUNS = 5

/** How long the app takes to start and to draw its frames, with the baseline profile applied. */
@RunWith(AndroidJUnit4::class)
class AppBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldStart() =
        rule.measureRepeated(
            packageName = APP,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(),
            startupMode = StartupMode.COLD,
            iterations = RUNS,
            setupBlock = { pressHome() },
        ) {
            startActivityAndWait()
        }

    @Test
    fun turningPages() =
        rule.measureRepeated(
            packageName = APP,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(),
            iterations = RUNS,
            setupBlock = { openCalendar() },
        ) {
            turnPages()
        }
}

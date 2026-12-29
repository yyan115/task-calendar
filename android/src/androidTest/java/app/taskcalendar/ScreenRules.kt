package app.taskcalendar

import android.graphics.Bitmap
import android.os.Build
import android.view.WindowInsets
import androidx.compose.ui.test.isRoot
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/**
 * Rules that hold on every screen, whatever its size, font, theme or navigation type:
 * no text is cut off, controls are large enough to touch, do not overlap each other
 * and are not under the system bars.
 */
class ScreenRules(
    private val app: App,
) {
    private val arguments = InstrumentationRegistry.getArguments()
    private val config = arguments.getString("config") ?: "default"
    private val pictures = arguments.getString("screenshots") == "true"
    val violations = mutableListOf<String>()

    fun check(screen: String) {
        app.waitForIdle()
        if (pictures) save(screen)
        val density = context.resources.displayMetrics.density
        val bars = systemBars()
        val roots = app.onAllNodes(isRoot(), useUnmergedTree = true)
        val count = roots.fetchSemanticsNodes().size
        report(screen, listOfNotNull(fillFault()))
        for (index in 0 until count) {
            roots[index].fetchSemanticsNode().walk { node -> report(screen, textFaults(node)) }
            val merged = app.onAllNodes(isRoot())[index].fetchSemanticsNode()
            val window =
                Window(
                    merged,
                    density,
                    bars.takeIf { index == 0 },
                    behind = index < count - 1,
                )
            report(screen, controlFaults(window))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                report(screen, listOfNotNull(app.accessibilityFault(index)))
            }
        }
    }

    /** The buttons of a dialog stay reachable while the keyboard is open. */
    fun checkAboveKeyboard(
        screen: String,
        vararg labels: String,
    ) {
        val faults = app.keyboardFaults(labels.toList())
        if (pictures || faults.isNotEmpty()) save("$screen-typing")
        report(screen, faults)
    }

    private fun report(
        screen: String,
        faults: List<String>,
    ) {
        violations += faults.map { "$config / $screen: $it" }
    }

    private fun systemBars(): Bars {
        var bars = Bars(0, 0, 0, 0)
        app.activityRule.scenario.onActivity { activity ->
            val insets =
                activity.window.decorView.rootWindowInsets
                    .getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            bars = Bars(insets.left, insets.top, insets.right, insets.bottom)
        }
        return bars
    }

    /** The app draws over its whole window, and is not boxed in after a turn of the screen. */
    private fun fillFault(): String? {
        var fault: String? = null
        app.activityRule.scenario.onActivity { activity ->
            val window = activity.windowManager.currentWindowMetrics.bounds
            val drawn = activity.window.decorView
            if (drawn.width != window.width() || drawn.height != window.height()) {
                fault = "drawn ${drawn.width}x${drawn.height} in a window of $window"
            }
        }
        return fault
    }

    private fun save(screen: String) {
        // Idle means composed and measured. The frame reaches the screen a moment later.
        app.settle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val bitmap = automation.takeScreenshot() ?: return
        val folder = File(context.filesDir, "screens").apply { mkdirs() }
        File(folder, "$config--$screen.png").outputStream().use {
            val _ = bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
        }
    }
}

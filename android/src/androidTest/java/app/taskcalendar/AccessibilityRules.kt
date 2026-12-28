package app.taskcalendar

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityViewCheckException

/** A row ends at the edge of the screen when it is this close to it. */
private const val ROUNDING_PX = 2

/** As much of the text of a failed check as a report keeps. */
private const val MESSAGE_LENGTH = 600

private val boundsPattern = Regex("""\[(\d+),(\d+)]\[(\d+),(\d+)]""")

/** A row that is only partly scrolled into view reports a tiny size at the bottom edge. */
private fun cutByScreenEdge(finding: String): Boolean {
    val metrics = context.resources.displayMetrics
    val (_, top, _, bottom) = boundsPattern.find(finding)?.destructured ?: return false
    val atEdge = bottom.toInt() >= metrics.heightPixels - ROUNDING_PX
    return atEdge && bottom.toInt() - top.toInt() < TOUCH_DP * metrics.density
}

private fun faultIn(message: String): String? {
    val findings = message.lines().filter { "View with bounds" in it || "View " in it }
    val faults = findings.filterNot(::cutByScreenEdge)
    if (faults.isEmpty() && findings.isNotEmpty()) return null
    val shown = faults.ifEmpty { listOf(message) }.joinToString().take(MESSAGE_LENGTH)
    return "accessibility: $shown"
}

/** Google's accessibility checks of one window: labels, contrast and touch size. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal fun App.accessibilityFault(window: Int): String? {
    enableAccessibilityChecks()
    return try {
        // The checks report what they find by throwing.
        onAllNodes(isRoot())[window].tryPerformAccessibilityChecks()
        null
    } catch (error: AccessibilityViewCheckException) {
        faultIn(error.message.orEmpty())
    } finally {
        disableAccessibilityChecks()
    }
}

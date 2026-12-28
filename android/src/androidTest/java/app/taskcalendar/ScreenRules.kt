package app.taskcalendar

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.WindowInsets
import android.view.accessibility.AccessibilityWindowInfo
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import java.io.File

/** How long one tap has to open the keyboard before the field is tapped again. */
private const val TAP_MILLIS = 5_000L

private const val POLL_MILLIS = 250L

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
        for (index in 0 until count) {
            val unmerged = roots[index].fetchSemanticsNode()
            unmerged.walk { node -> checkText(screen, node) }
            val merged = app.onAllNodes(isRoot())[index].fetchSemanticsNode()
            checkControls(
                screen,
                merged,
                density,
                bars.takeIf { index == 0 },
                behind = index < count - 1,
            )
            if (Build.VERSION.SDK_INT >= 34) checkAccessibility(screen, index)
        }
    }

    /** Taps [field] until the keyboard is open. A window that has just opened may not take a tap yet. */
    fun openKeyboard(field: SemanticsNodeInteraction) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.serviceInfo =
            automation.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
        val _ =
            waitFor("the keyboard") {
                val _ = field.performClick()
                val opensWithin = SystemClock.elapsedRealtime() + TAP_MILLIS
                while (SystemClock.elapsedRealtime() < opensWithin && !keyboardOpen(automation)) {
                    SystemClock.sleep(POLL_MILLIS)
                }
                Unit.takeIf { keyboardOpen(automation) }
            }
    }

    private fun keyboardOpen(automation: UiAutomation): Boolean =
        automation.windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }

    /** The buttons of a dialog stay reachable while the keyboard is open. */
    fun checkAboveKeyboard(
        screen: String,
        vararg labels: String,
    ) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.serviceInfo =
            automation.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
        app.waitForIdle()
        val keyboard =
            runCatching {
                // The first start of the keyboard takes long on a slow machine.
                waitFor("the keyboard") {
                    automation.windows.find { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
                }
            }.getOrNull()
        if (keyboard == null) {
            report(screen, "the keyboard did not open")
            return
        }

        // The dialog moves as the keyboard arrives, so what counts is where it comes to rest.
        fun covered(): List<String> {
            val window =
                automation.windows.find { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
                    ?: return emptyList()
            val top =
                android.graphics
                    .Rect()
                    .also(window::getBoundsInScreen)
                    .top
            val buttons =
                labels.mapNotNull { label ->
                    val bottom = device.findObject(By.text(label))?.visibleBounds?.bottom
                    when {
                        bottom == null -> {
                            "$label is out of sight while typing"
                        }

                        bottom > top -> {
                            "$label is under the keyboard (ends at $bottom, keyboard at $top)"
                        }

                        else -> {
                            null
                        }
                    }
                }
            // What is typed stays in sight too.
            val field =
                app
                    .onAllNodes(hasSetTextAction() and isFocused(), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .firstOrNull()
            val density = context.resources.displayMetrics.density
            val typed =
                if (field == null) {
                    "no field has the focus while typing"
                } else {
                    val visible = field.boundsInRoot
                    val windowTop =
                        field.layoutInfo.coordinates
                            .positionOnScreen()
                            .y - field.positionInRoot.y
                    val bottom = windowTop + visible.bottom
                    when {
                        bottom > top -> {
                            "the typed field is under the keyboard (ends $bottom, keyboard $top)"
                        }

                        visible.height < 24 * density -> {
                            "the typed field is out of sight (${visible.height} px high)"
                        }

                        else -> {
                            null
                        }
                    }
                }
            return buttons + listOfNotNull(typed)
        }
        SystemClock.sleep(1_000)
        var faults = covered()
        var attempts = 0
        while (faults.isNotEmpty() && attempts++ < 10) {
            SystemClock.sleep(500)
            faults = covered()
        }
        if (pictures || faults.isNotEmpty()) save("$screen-typing")
        faults.forEach { report(screen, it) }
    }

    /**
     * Google's accessibility checks: labels, contrast and touch size. A row that is only partly
     * scrolled into view reports a tiny size at the bottom edge, which is not a fault.
     */
    @RequiresApi(34)
    private fun checkAccessibility(
        screen: String,
        index: Int,
    ) {
        val screenHeight = context.resources.displayMetrics.heightPixels
        val minimum = 48 * context.resources.displayMetrics.density
        app.enableAccessibilityChecks()
        try {
            app.onAllNodes(isRoot())[index].tryPerformAccessibilityChecks()
        } catch (error: Throwable) {
            val findings =
                error.message
                    .orEmpty()
                    .lines()
                    .filter { "View with bounds" in it || "View " in it }
            val faults =
                findings.filterNot { line ->
                    val box = Regex("""\[(\d+),(\d+)]\[(\d+),(\d+)]""").find(line)?.destructured
                    box != null && box.component4().toInt() >= screenHeight - 2 &&
                        box.component4().toInt() - box.component2().toInt() < minimum
                }
            if (faults.isNotEmpty() || findings.isEmpty()) {
                report(
                    screen,
                    "accessibility: " +
                        (faults.ifEmpty { listOf(error.message.orEmpty()) }).joinToString().take(
                            600,
                        ),
                )
            }
        } finally {
            app.disableAccessibilityChecks()
        }
    }

    private fun report(
        screen: String,
        message: String,
    ) {
        violations += "$config / $screen: $message"
    }

    private fun SemanticsNode.walk(visit: (SemanticsNode) -> Unit) {
        visit(this)
        children.forEach { it.walk(visit) }
    }

    private fun SemanticsNode.scrolls(): Boolean {
        var node: SemanticsNode? = parent
        while (node != null) {
            if (node.config.contains(SemanticsProperties.VerticalScrollAxisRange) ||
                node.config.contains(SemanticsProperties.HorizontalScrollAxisRange)
            ) {
                return true
            }
            node = node.parent
        }
        return false
    }

    /** The size the node wants, before any parent cuts it off. */
    private fun SemanticsNode.fullBounds() =
        Rect(
            positionInRoot.x,
            positionInRoot.y,
            positionInRoot.x + size.width,
            positionInRoot.y + size.height,
        )

    private fun SemanticsNode.whole(): Boolean {
        val full = fullBounds()
        val visible = boundsInRoot
        return visible.width >= full.width - 1 && visible.height >= full.height - 1
    }

    private fun checkText(
        screen: String,
        node: SemanticsNode,
    ) {
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString() ?: return
        if (node.config.contains(SemanticsProperties.EditableText)) return
        // Names in the month view are shortened with an ellipsis on purpose.
        val shortened = node.config.getOrNull(SemanticsProperties.TestTag) == "chip"
        val results = mutableListOf<TextLayoutResult>()
        val _ =
            node.config
                .getOrNull(SemanticsActions.GetTextLayoutResult)
                ?.action
                ?.invoke(results)
        val layout = results.firstOrNull()
        if (!shortened && layout != null &&
            cutOff(layout, node)
        ) {
            report(screen, "text cut off: \"$text\"")
        }
        if (!shortened && layout != null &&
            wordSplit(layout)
        ) {
            report(screen, "word split over two lines: \"$text\"")
        }
        if (!node.scrolls() && node.size.width > 0 &&
            !node.whole()
        ) {
            report(screen, "text partly hidden: \"$text\"")
        }
    }

    /** Measured line by line: the layout result's overflow flag is not reliable for plain text. */
    private fun cutOff(
        layout: TextLayoutResult,
        node: SemanticsNode,
    ): Boolean {
        if (layout.lineCount == 0) return false
        val lines = 0 until layout.lineCount
        val last = layout.lineCount - 1
        return lines.any { layout.isLineEllipsized(it) } ||
            layout.getLineEnd(last) < layout.layoutInput.text.length ||
            lines.any { layout.getLineRight(it) - layout.getLineLeft(it) > node.size.width + 1 } ||
            layout.getLineBottom(last) > node.size.height + 1
    }

    /** A word of ordinary length split over two lines means that its column is too narrow. */
    private fun wordSplit(layout: TextLayoutResult): Boolean {
        val text = layout.layoutInput.text.text
        return (0 until layout.lineCount - 1).any { line ->
            val end = layout.getLineEnd(line)
            end in 1 until text.length && text[end - 1].isLetter() && text[end].isLetter() &&
                text.substring(0, end).takeLastWhile(Char::isLetter).length +
                text.substring(end).takeWhile(Char::isLetter).length <= 15
        }
    }

    private fun name(node: SemanticsNode): String =
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
            ?: node.config.getOrNull(SemanticsProperties.TestTag)
            ?: "node ${node.id}"

    private fun checkControls(
        screen: String,
        root: SemanticsNode,
        density: Float,
        bars: Bars?,
        behind: Boolean,
    ) {
        val controls = mutableListOf<SemanticsNode>()
        root.walk {
            if (it.config.contains(SemanticsActions.OnClick) && it.size.width > 0) controls += it
        }
        // The dimmed area behind a sheet covers the whole window and is not a control to aim at.
        // A list keeps some rows ready outside the screen without placing them.
        val visible =
            controls.filter {
                it.placed() && it.whole() &&
                    !(it.size.width >= root.size.width && it.size.height >= root.size.height * 0.9f)
            }
        val minimum = 48 * density - 1
        for (control in visible) {
            // Text fields and sheet scrims size themselves.
            if (control.config.contains(SemanticsProperties.EditableText)) continue
            val touch = control.touchBoundsInRoot
            // A window behind a dialog takes no touches, and may report no touch area at all.
            if (behind && touch.isEmpty) continue
            if (touch.width < minimum || touch.height < minimum) {
                report(
                    screen,
                    "too small to touch: ${name(control)} " +
                        "${(touch.width / density).toInt()}x${(touch.height / density).toInt()} dp",
                )
            }
            if (bars != null && !control.scrolls()) {
                val box = control.boundsInRoot
                val height = root.size.height.toFloat()
                val width = root.size.width.toFloat()
                if (box.top < bars.top - 1 || box.bottom > height - bars.bottom + 1 ||
                    box.left < bars.left - 1 || box.right > width - bars.right + 1
                ) {
                    report(screen, "under the system bars: ${name(control)}")
                }
            }
        }
        for ((i, first) in visible.withIndex()) {
            for (second in visible.drop(i + 1)) {
                if (first.isInside(second) || second.isInside(first)) continue
                // The add button floats above the content, which keeps room at its end to clear it.
                if (first.floats() || second.floats()) continue
                val overlap = first.boundsInRoot.intersect(second.boundsInRoot)
                // Joined buttons share their border, so a sliver of two dp is not an overlap.
                if (overlap.width > 2 * density && overlap.height > 2 * density) {
                    report(
                        screen,
                        "controls overlap: ${name(first)} ${first.boundsInRoot} " +
                            "and ${name(second)} ${second.boundsInRoot}",
                    )
                }
            }
        }
    }

    private fun SemanticsNode.placed(): Boolean =
        generateSequence(this) { it.parent }.all { it.layoutInfo.isPlaced }

    private fun SemanticsNode.isInside(other: SemanticsNode): Boolean =
        generateSequence(parent) { it.parent }.any { it.id == other.id }

    private fun SemanticsNode.floats(): Boolean =
        config.getOrNull(SemanticsProperties.TestTag) == "add-button"

    private data class Bars(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    )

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

    private fun save(screen: String) {
        // Idle means composed and measured. The frame reaches the screen a moment later.
        device.waitForIdle()
        SystemClock.sleep(700)
        val bitmap =
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val folder = File(context.filesDir, "screens").apply { mkdirs() }
        File(folder, "$config--$screen.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

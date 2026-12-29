package app.taskcalendar

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties

/** The smallest touch target, in dp. */
internal const val TOUCH_DP = 48

/** Joined buttons share their border, so a sliver of this many dp is not an overlap. */
private const val SHARED_BORDER_DP = 2

/** A control that covers this much of the height of the window is the area behind a sheet. */
private const val SCRIM_SHARE = 0.9f

internal data class Bars(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/**
 * The window that is being checked. [bars] is null for a window that the system bars leave alone.
 */
internal class Window(
    val root: SemanticsNode,
    val density: Float,
    val bars: Bars?,
    /** Another window is in front. */
    val behind: Boolean,
)

private fun Window.controls(): List<SemanticsNode> {
    val controls = mutableListOf<SemanticsNode>()
    root.walk {
        if (it.config.contains(SemanticsActions.OnClick) && it.size.width > 0) controls += it
    }
    // The dimmed area behind a sheet covers the whole window and is not a control to aim at.
    // A list keeps some rows ready outside the screen without placing them.
    return controls.filter {
        val covering =
            it.size.width >= root.size.width && it.size.height >= root.size.height * SCRIM_SHARE
        it.placed() && it.whole() && !covering
    }
}

private fun Window.sizeFault(control: SemanticsNode): String? {
    // Text fields and sheet scrims size themselves.
    if (control.config.contains(SemanticsProperties.EditableText)) return null
    val touch = control.touchBoundsInRoot
    // A window behind a dialog takes no touches, and may report no touch area at all.
    if (behind && touch.isEmpty) return null
    val minimum = TOUCH_DP * density - 1
    if (touch.width >= minimum && touch.height >= minimum) return null
    val width = (touch.width / density).toInt()
    val height = (touch.height / density).toInt()
    return "too small to touch: ${control.label()} ${width}x$height dp"
}

/** A control that a screen reader cannot name. */
private fun labelFault(control: SemanticsNode): String? {
    val config = control.config
    val named =
        config.contains(SemanticsProperties.Text) ||
            config.contains(SemanticsProperties.ContentDescription) ||
            config.contains(SemanticsProperties.EditableText)
    return "no label: ${control.label()} ${control.boundsInRoot}".takeUnless { named }
}

private fun Window.barFault(control: SemanticsNode): String? {
    val insets = bars ?: return null
    if (control.scrolls() || control.config.contains(SemanticsProperties.EditableText)) return null
    val box = control.boundsInRoot
    val inHeight = box.top >= insets.top - 1 && box.bottom <= root.size.height - insets.bottom + 1
    val inWidth = box.left >= insets.left - 1 && box.right <= root.size.width - insets.right + 1
    return "under the system bars: ${control.label()}".takeUnless { inHeight && inWidth }
}

private fun Window.overlapFault(
    first: SemanticsNode,
    second: SemanticsNode,
): String? {
    val nested = first.isInside(second) || second.isInside(first)
    // The add button floats above the content, which keeps room at its end to clear it.
    if (nested || first.floats() || second.floats()) return null
    val overlap = first.boundsInRoot.intersect(second.boundsInRoot)
    val sliver = SHARED_BORDER_DP * density
    if (overlap.width <= sliver || overlap.height <= sliver) return null
    return "controls overlap: ${first.label()} ${first.boundsInRoot} " +
        "and ${second.label()} ${second.boundsInRoot}"
}

/** Controls that are too small, unnamed, under the system bars or on top of each other. */
internal fun controlFaults(window: Window): List<String> {
    val visible = window.controls()
    val single =
        visible.flatMap {
            listOfNotNull(window.sizeFault(it), window.barFault(it), labelFault(it))
        }
    val paired =
        visible.flatMapIndexed { index, first ->
            visible.drop(index + 1).mapNotNull { window.overlapFault(first, it) }
        }
    return single + paired
}

package app.taskcalendar

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull

/** Visits the node and every node below it. */
internal fun SemanticsNode.walk(visit: (SemanticsNode) -> Unit) {
    val open = mutableListOf(this)
    var next = 0
    // Each node is added once, by its only parent.
    for (step in 0 until MOST_NODES) {
        if (next == open.size) break
        val node = open[next++]
        visit(node)
        open.addAll(node.children)
    }
}

/** Far more nodes than any screen holds. */
private const val MOST_NODES = 100_000

private fun SemanticsNode.ancestors(): Sequence<SemanticsNode> =
    generateSequence(parent) { it.parent }

internal fun SemanticsNode.scrolls(): Boolean =
    ancestors().any {
        it.config.contains(SemanticsProperties.VerticalScrollAxisRange) ||
            it.config.contains(SemanticsProperties.HorizontalScrollAxisRange)
    }

/** The size the node wants, before any parent cuts it off. */
private fun SemanticsNode.fullBounds() =
    Rect(
        positionInRoot.x,
        positionInRoot.y,
        positionInRoot.x + size.width,
        positionInRoot.y + size.height,
    )

/** Whether all of the node is visible, to within a pixel of rounding. */
internal fun SemanticsNode.whole(): Boolean {
    val full = fullBounds()
    val visible = boundsInRoot
    return visible.width >= full.width - 1 && visible.height >= full.height - 1
}

internal fun SemanticsNode.placed(): Boolean =
    layoutInfo.isPlaced && ancestors().all { it.layoutInfo.isPlaced }

internal fun SemanticsNode.isInside(other: SemanticsNode): Boolean =
    ancestors().any { it.id == other.id }

internal fun SemanticsNode.floats(): Boolean =
    config.getOrNull(SemanticsProperties.TestTag) == "add-button"

/** What a fault report calls a node. */
internal fun SemanticsNode.label(): String =
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.TestTag)
        ?: "node $id"

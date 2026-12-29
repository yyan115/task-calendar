package app.taskcalendar

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult

/** A word of this many letters or fewer is of ordinary length. */
private const val ORDINARY_WORD = 15

/** A line of more characters than this is hard to follow. */
private const val LONGEST_LINE = 75

private fun SemanticsNode.textLayout(): TextLayoutResult? {
    val results = mutableListOf<TextLayoutResult>()
    val _ = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    return results.firstOrNull()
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

private fun splitsWord(
    text: String,
    end: Int,
): Boolean {
    val inside = end in 1 until text.length
    if (!inside || !text[end - 1].isLetter() || !text[end].isLetter()) return false
    val before = text.substring(0, end).takeLastWhile(Char::isLetter)
    val after = text.substring(end).takeWhile(Char::isLetter)
    return before.length + after.length <= ORDINARY_WORD
}

/** A word of ordinary length split over two lines means that its column is too narrow. */
private fun wordSplit(layout: TextLayoutResult): Boolean {
    val text = layout.layoutInput.text.text
    return (0 until layout.lineCount - 1).any { splitsWord(text, layout.getLineEnd(it)) }
}

private fun tooLong(layout: TextLayoutResult): Boolean =
    (0 until layout.lineCount).any {
        layout.getLineEnd(it, visibleEnd = true) - layout.getLineStart(it) > LONGEST_LINE
    }

/** What is wrong with the text of a node. */
internal fun textFaults(node: SemanticsNode): List<String> {
    val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
    if (text == null || node.config.contains(SemanticsProperties.EditableText)) return emptyList()
    // Names in the month view are shortened with an ellipsis on purpose.
    val shortened = node.config.getOrNull(SemanticsProperties.TestTag) == "chip"
    val layout = node.textLayout().takeUnless { shortened }
    val hidden = !node.scrolls() && node.size.width > 0 && !node.whole()
    return listOfNotNull(
        "text cut off: \"$text\"".takeIf { layout != null && cutOff(layout, node) },
        "word split over two lines: \"$text\"".takeIf { layout != null && wordSplit(layout) },
        "text partly hidden: \"$text\"".takeIf { hidden },
        "line longer than $LONGEST_LINE characters: \"$text\"".takeIf {
            layout != null && tooLong(layout)
        },
    )
}

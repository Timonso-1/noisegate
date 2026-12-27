package dev.timonso.noisegate.chat

import dev.timonso.noisegate.compat.Versioned
import dev.timonso.noisegate.core.TextEdit
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style

/** Applies text edits to a chat message and keeps its colours, hover texts and links. */
object ComponentEditor {
    private class Segment(val text: String, val style: Style)

    fun apply(content: Component, edits: List<TextEdit>): Component {
        if (edits.isEmpty()) return content

        val result = Component.empty()
        fun append(text: String, style: Style) {
            if (text.isNotEmpty()) result.append(Component.literal(text).withStyle(style))
        }

        var segmentStart = 0
        for (segment in split(content)) {
            val segmentEnd = segmentStart + segment.text.length
            var position = segmentStart
            while (position < segmentEnd) {
                val edit = edits.find { position in it.range }
                val end = if (edit != null) {
                    minOf(edit.range.last + 1, segmentEnd)
                } else {
                    edits.map { it.range.first }.filter { it in position until segmentEnd }.minOrNull() ?: segmentEnd
                }
                val original = segment.text.substring(position - segmentStart, end - segmentStart)

                when {
                    edit == null -> append(original, segment.style)
                    edit.replacement == null -> append(original, highlight(segment.style, edit.color))
                    // An edit can span several segments, its replacement belongs into the first one.
                    position == edit.range.first -> append(edit.replacement, segment.style)
                }
                position = end
            }
            segmentStart = segmentEnd
        }
        return result
    }

    private fun highlight(style: Style, color: Int?): Style =
        if (color == null) style else style.withColor(color).withBold(true)

    /** The text of a message without styles. The positions in [TextEdit] refer to it. */
    fun textOf(content: Component): String = split(content).joinToString("") { it.text }

    private fun split(content: Component): List<Segment> = buildList {
        Versioned.forEachPart(content) { style, text -> add(Segment(text, style)) }
    }
}

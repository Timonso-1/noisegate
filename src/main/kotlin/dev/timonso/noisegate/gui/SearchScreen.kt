package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.ChatHistory
import dev.timonso.noisegate.chat.ShownMessage
import dev.timonso.noisegate.core.ChatSearch
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import java.time.format.DateTimeFormatter

/** Finds messages of this session by words or names. A click copies one. */
class SearchScreen(parent: Screen?) : PanelScreen(text("search.title"), parent) {

    private class Line(val message: ShownMessage, val text: FormattedCharSequence, val isFirst: Boolean)

    private var query = ""
    private var scroll = 0
    private var copied = false

    private var lines = emptyList<Line>()
    private var found = 0

    private val listTop: Int get() = top + HEADER_HEIGHT + 28
    private val rows: Int get() = ((bottom - 30 - listTop) / ROW).coerceAtLeast(1)

    override fun build() {
        drawHeader(title.string)
        val box = addInput(left, top + HEADER_HEIGHT + 4, contentWidth, 18, title, query, text("search.hint")) {
            query = it
            scroll = 0
            copied = false
            search()
        }
        setFocused(box)
        search()
        draw(::drawResults)
        add(FlatButton(right - 70, bottom - 24, 70, 16, CommonComponents.GUI_DONE, onClick = ::onClose))
    }

    /** Newest messages first. */
    private fun search() {
        val matches = ChatHistory.messages.asReversed().filter { query.isBlank() || ChatSearch.matches(it.info.text, query.trim()) }
        found = matches.size
        lines = matches.flatMap { message ->
            font.split(message.content, contentWidth - TIME_WIDTH).mapIndexed { index, part -> Line(message, part, index == 0) }
        }
    }

    private fun drawResults(graphics: GuiGraphicsExtractor) {
        scroll = scroll.coerceIn(0, (lines.size - rows).coerceAtLeast(0))
        for (index in scroll until minOf(scroll + rows, lines.size)) {
            val line = lines[index]
            val y = listTop + (index - scroll) * ROW
            if (line.isFirst) graphics.text(font, TIME.format(line.message.time), left, y, Theme.TEXT_MUTED, false)
            graphics.text(font, line.text, left + TIME_WIDTH, y, Theme.TEXT, false)
        }
        val status: Component = if (copied) text("search.copied") else text("search.found", found)
        graphics.text(font, status, left, bottom - 20, Theme.TEXT_MUTED, false)
    }

    /** The message in the line at [y], or null. */
    private fun messageAt(x: Double, y: Double): ShownMessage? {
        if (x < left || x >= right || y < listTop) return null
        val row = (y - listTop).toInt() / ROW
        return if (row < rows) lines.getOrNull(scroll + row)?.message else null
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true
        val message = messageAt(event.x(), event.y()) ?: return false
        minecraft.keyboardHandler.clipboard = message.info.text
        copied = true
        return true
    }

    override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        scroll = (scroll - scrollY.toInt() * 3).coerceIn(0, (lines.size - rows).coerceAtLeast(0))
        return true
    }

    private companion object {
        const val ROW = 10
        const val TIME_WIDTH = 32
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

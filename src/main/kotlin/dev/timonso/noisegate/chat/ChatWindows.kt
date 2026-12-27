package dev.timonso.noisegate.chat

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.TabFilter
import dev.timonso.noisegate.core.WindowPlacement
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ActiveTextCollector
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.TextAlignment
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.util.FormattedCharSequence

/** The chat windows that can be placed anywhere on the screen. */
object ChatWindows {
    private class Line(val message: ShownMessage, val text: FormattedCharSequence)

    class Window(tab: ChatTab, val placement: WindowPlacement, playerName: String) {
        private val filter = TabFilter(tab, playerName)
        private val exclusive = !tab.alsoInMainChat
        private var lines = emptyList<Line>()
        private var wrappedWidth = 0
        private var scroll = 0

        fun shows(info: MessageInfo): Boolean = filter.shows(info.text, info.fromPlayer, info.highlighted)

        /** Whether the normal chat leaves out this message, because it has its place here. */
        fun claims(info: MessageInfo): Boolean = exclusive && shows(info)

        /** Wraps the messages again the next time the window is drawn. */
        fun invalidate() {
            wrappedWidth = 0
        }

        fun area(): Area {
            val screen = Minecraft.getInstance().window
            return placement.areaOn(screen.guiScaledWidth, screen.guiScaledHeight)
        }

        fun scrollBy(amount: Int) {
            scroll = (scroll + amount).coerceIn(0, (lines.size - placement.lines).coerceAtLeast(0))
        }

        fun draw(graphics: GuiGraphicsExtractor, focused: Boolean) {
            if (!focused) scroll = 0
            val client = Minecraft.getInstance()
            val backgroundOpacity = client.options.textBackgroundOpacity().get()
            val area = area()

            val hoverable = graphics.textRenderer(GuiGraphicsExtractor.HoveredTextEffects.TOOLTIP_AND_CURSOR)
            forEachVisibleLine(area, focused) { line, y, opacity ->
                graphics.fill(area.x, y, area.right, y + WindowPlacement.LINE_HEIGHT, alpha(opacity * backgroundOpacity))
                line.message.tag?.let { tag ->
                    val color = alpha(opacity) or (tag.indicatorColor() and 0xFFFFFF)
                    graphics.fill(area.x, y, area.x + 2, y + WindowPlacement.LINE_HEIGHT, color)
                }
                if (focused) {
                    hoverable.accept(TextAlignment.LEFT, area.x + TEXT_OFFSET, y + 1, line.text)
                } else {
                    graphics.text(client.font, line.text, area.x + TEXT_OFFSET, y + 1, alpha(opacity) or 0xFFFFFF, true)
                }
            }
        }

        fun collectClickable(collector: ActiveTextCollector) {
            val area = area()
            forEachVisibleLine(area, focused = true) { line, y, _ ->
                collector.accept(TextAlignment.LEFT, area.x + TEXT_OFFSET, y + 1, line.text)
            }
        }

        private fun forEachVisibleLine(area: Area, focused: Boolean, action: (Line, y: Int, opacity: Double) -> Unit) {
            wrap(area.width)
            val maxLines = area.height / WindowPlacement.LINE_HEIGHT
            val end = lines.size - scroll
            val visible = lines.subList((end - maxLines).coerceAtLeast(0), end)
                .map { it to if (focused) 1.0 else fading(it.message.age) }
                .filter { (_, opacity) -> opacity > 0.02 }

            // Windows in the upper half hang from their top edge, the others stand on their bottom edge.
            val hangs = area.y + area.height / 2 < Minecraft.getInstance().window.guiScaledHeight / 2
            var y = if (hangs) area.y else area.bottom - visible.size * WindowPlacement.LINE_HEIGHT
            for ((line, opacity) in visible) {
                action(line, y, opacity)
                y += WindowPlacement.LINE_HEIGHT
            }
        }

        private fun wrap(width: Int) {
            if (width == wrappedWidth) return
            wrappedWidth = width
            val font = Minecraft.getInstance().font
            lines = ChatHistory.messages.filter { shows(it.info) }.flatMap { message ->
                font.split(message.content, width - TEXT_OFFSET - 2).map { Line(message, it) }
            }
            scrollBy(0)
        }
    }

    private const val TEXT_OFFSET = 4
    private const val VISIBLE_MILLIS = 10_000L
    private const val FADE_MILLIS = 1_000.0

    var windows: List<Window> = emptyList()
        private set

    fun rebuild(tabs: List<ChatTab>, playerName: String) {
        windows = tabs.mapNotNull { tab -> tab.window?.let { Window(tab, it, playerName) } }
    }

    fun claims(info: MessageInfo): Boolean = Noisegate.config.enabled && windows.any { it.claims(info) }

    /** Has to be called when [ChatHistory] has changed. */
    fun onHistoryChanged() = windows.forEach { it.invalidate() }

    /** Called by ChatComponentMixin right after the normal chat was drawn. */
    @JvmStatic
    fun draw(graphics: GuiGraphicsExtractor) {
        if (!Noisegate.config.enabled) return
        val focused = Minecraft.getInstance().gui.screen() is ChatScreen
        windows.forEach { it.draw(graphics, focused) }
    }

    /** Called by ChatComponentMixin when the game looks for the text under the mouse. */
    @JvmStatic
    fun collectClickable(collector: ActiveTextCollector) {
        if (Noisegate.config.enabled) windows.forEach { it.collectClickable(collector) }
    }

    /** Scrolls the window under the mouse. Returns false if there is none. */
    fun scrollAt(x: Double, y: Double, amount: Int): Boolean {
        if (!Noisegate.config.enabled) return false
        val window = windows.lastOrNull { it.area().contains(x, y) } ?: return false
        window.scrollBy(amount)
        return true
    }

    private fun fading(age: Long): Double = ((VISIBLE_MILLIS - age) / FADE_MILLIS).coerceIn(0.0, 1.0)

    private fun alpha(opacity: Double): Int = (opacity * 255).toInt().coerceIn(0, 255) shl 24
}

package dev.timonso.noisegate.chat

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.TabFilter
import dev.timonso.noisegate.core.WindowLayout
import dev.timonso.noisegate.core.WindowPlacement
import dev.timonso.noisegate.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ActiveTextCollector
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.TextAlignment
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.util.FormattedCharSequence

/** The chat windows that can be placed anywhere on the screen. */
object ChatWindows {
    private class Line(val message: ShownMessage, val text: FormattedCharSequence)

    abstract class Window(val placement: WindowPlacement, private val mayHang: Boolean = true) {
        /** Asked every time, because the title of the main chat changes with the selected tab. */
        abstract val title: String
        protected abstract val color: Int

        /** The newest lines, oldest first. Only as many as were needed so far. */
        private var lines = emptyList<Line>()
        private var complete = false
        private var wrappedWidth = 0
        private var scroll = 0

        /** Everything that belongs into this window, newest first. */
        protected abstract fun messages(): Sequence<ShownMessage>

        /** Wraps the messages again the next time the window is drawn. */
        fun invalidate() {
            wrappedWidth = 0
        }

        fun area(): Area {
            val screen = Minecraft.getInstance().window
            return placement.areaOn(screen.guiScaledWidth, screen.guiScaledHeight)
        }

        private fun layout(focused: Boolean): WindowLayout =
            WindowLayout(area(), Minecraft.getInstance().window.guiScaledHeight, focused, mayHang)

        fun scrollBy(amount: Int) {
            // Scrolling is only possible while the chat is open.
            val layout = layout(focused = true)
            val target = (scroll + amount).coerceAtLeast(0)
            wrap(layout.text.width, target + layout.lines)
            scroll = target.coerceAtMost((lines.size - layout.lines).coerceAtLeast(0))
        }

        fun draw(graphics: GuiGraphicsExtractor, focused: Boolean) {
            if (!focused) scroll = 0
            val client = Minecraft.getInstance()
            val backgroundOpacity = client.options.textBackgroundOpacity().get()
            val layout = layout(focused)
            val area = layout.text

            // With the chat open the whole window is visible, even if it is empty.
            layout.title?.let { title ->
                val top = minOf(title.y, area.y)
                val bottom = maxOf(title.bottom, area.bottom)
                graphics.fill(area.x, top, area.right, bottom, alpha(backgroundOpacity.coerceAtLeast(MIN_OPEN_OPACITY)))
                drawTitle(graphics, title)
            }

            val hoverable = graphics.textRenderer(GuiGraphicsExtractor.HoveredTextEffects.TOOLTIP_AND_CURSOR)
            forEachVisibleLine(layout, focused) { line, y, opacity ->
                if (!focused) {
                    graphics.fill(area.x, y, area.right, y + WindowPlacement.LINE_HEIGHT, alpha(opacity * backgroundOpacity))
                }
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

        /** Looks like a selected tab of the tab bar. */
        private fun drawTitle(graphics: GuiGraphicsExtractor, title: Area) {
            val font = Minecraft.getInstance().font
            val name = font.plainSubstrByWidth(this.title, title.width - 8)
            val right = title.x + font.width(name) + 8
            graphics.fill(title.x, title.y, right, title.bottom, Theme.dark(color))
            graphics.fill(title.x, title.bottom - 1, title.right, title.bottom, Theme.opaque(color))
            graphics.text(font, name, title.x + 4, title.y + 2, Theme.opaque(color), false)
        }

        fun messageAt(x: Double, y: Double): ShownMessage? {
            var found: ShownMessage? = null
            forEachVisibleLine(layout(focused = true), focused = true) { line, lineY, _ ->
                val area = area()
                if (x >= area.x && x < area.right && y >= lineY && y < lineY + WindowPlacement.LINE_HEIGHT) found = line.message
            }
            return found
        }

        fun collectClickable(collector: ActiveTextCollector) {
            val layout = layout(focused = true)
            forEachVisibleLine(layout, focused = true) { line, y, _ ->
                collector.accept(TextAlignment.LEFT, layout.text.x + TEXT_OFFSET, y + 1, line.text)
            }
        }

        private fun forEachVisibleLine(
            layout: WindowLayout, focused: Boolean, action: (Line, y: Int, opacity: Double) -> Unit,
        ) {
            val area = layout.text
            wrap(area.width, scroll + layout.lines)
            scroll = scroll.coerceAtMost((lines.size - layout.lines).coerceAtLeast(0))
            val end = lines.size - scroll
            val visible = lines.subList((end - layout.lines).coerceAtLeast(0), end)
                .map { it to if (focused) 1.0 else fading(it.message.age) }
                .filter { (_, opacity) -> opacity > 0.02 }

            var y = if (layout.hangs) area.y else area.bottom - visible.size * WindowPlacement.LINE_HEIGHT
            for ((line, opacity) in visible) {
                action(line, y, opacity)
                y += WindowPlacement.LINE_HEIGHT
            }
        }

        /**
         * Wraps the newest messages until there are [needed] lines. Older ones are left alone, so a long history
         * does not have to be wrapped again for every new message.
         */
        private fun wrap(width: Int, needed: Int) {
            if (width == wrappedWidth && (complete || lines.size >= needed)) return
            wrappedWidth = width
            val font = Minecraft.getInstance().font
            val newestFirst = ArrayList<Line>()
            val remaining = messages().iterator()
            while (newestFirst.size < needed && remaining.hasNext()) {
                val message = remaining.next()
                font.split(message.content, width - TEXT_OFFSET - 2).asReversed().forEach { newestFirst += Line(message, it) }
            }
            complete = !remaining.hasNext()
            lines = newestFirst.asReversed()
        }
    }

    /** A window with the messages of one tab. */
    class TabWindow(tab: ChatTab, placement: WindowPlacement, playerName: String) :
        Window(placement) {
        val name: String = tab.name
        override val title: String get() = name
        override val color: Int = tab.color
        private val filter = TabFilter(tab, playerName)
        private val exclusive = !tab.alsoInMainChat

        fun shows(info: MessageInfo): Boolean = filter.shows(info.text, info.fromPlayer, info.highlighted)

        /** Whether the main chat leaves out this message, because it has its place here. */
        fun claims(info: MessageInfo): Boolean = exclusive && shows(info)

        override fun messages(): Sequence<ShownMessage> =
            ChatHistory.messages.asReversed().asSequence().filter { shows(it.info) }
    }

    /** Takes the place of Minecraft's own chat once it was moved or resized. New messages are always at the bottom edge. */
    class MainWindow(placement: WindowPlacement) : Window(placement, mayHang = false) {
        override val title: String get() = ChatTabs.current?.name ?: Noisegate.text("main_chat.tab").string
        override val color: Int get() = ChatTabs.current?.color ?: Noisegate.config.mainChatColor

        /** Reads Minecraft's list, so messages that a moderator deletes disappear here as well. */
        override fun messages(): Sequence<ShownMessage> {
            val now = System.currentTimeMillis()
            val ticks = Minecraft.getInstance().gui.hud.guiTicks
            return FilterableChat.current().noisegateMessages().asSequence().filter { ChatTabs.shows(it.content()) }.map {
                val arrived = now - (ticks - it.addedTime()) * MILLIS_PER_TICK
                ShownMessage(it.content(), MessageInfo.of(it.content()), it.tag(), arrived)
            }
        }
    }

    private const val MILLIS_PER_TICK = 50L
    private const val CORNER = 6
    private const val GRIP_WIDTH = 56
    private const val HANDLE_ALPHA = 0x90 shl 24
    private const val TEXT_OFFSET = 4
    private const val MIN_OPEN_OPACITY = 0.3
    private const val VISIBLE_MILLIS = 10_000L
    private const val FADE_MILLIS = 1_000.0

    var windows: List<TabWindow> = emptyList()
        private set
    private var mainWindow: MainWindow? = null

    /** The names of the windows this message appears in. */
    fun namesShowing(info: MessageInfo): List<String> = windows.filter { it.shows(info) }.map { it.name }

    /** The title of the main chat if it was moved. */
    val mainTitle: String? get() = mainWindow?.title

    /** The message under the mouse in one of the windows. Only works while the chat is open. */
    fun messageAt(x: Double, y: Double): ShownMessage? =
        if (!Noisegate.config.enabled) null else allWindows().asReversed().firstNotNullOfOrNull { it.messageAt(x, y) }

    fun rebuild(tabs: List<ChatTab>, mainChat: WindowPlacement?, playerName: String) {
        windows = tabs.filter { it.enabled }.mapNotNull { tab -> tab.window?.let { TabWindow(tab, it, playerName) } }
        mainWindow = mainChat?.let(::MainWindow)
    }

    /** Whether the main chat was moved or resized, so this object draws it and Minecraft does not. */
    @JvmStatic
    fun replacesMainChat(): Boolean = Noisegate.config.enabled && mainWindow != null

    /** The place Minecraft gives the main chat, computed from the chat settings of the game. */
    fun defaultMainPlacement(screenWidth: Int, screenHeight: Int): WindowPlacement {
        val options = Minecraft.getInstance().options
        val width = (options.chatWidth().get() * 280 + 40).toInt() + TEXT_OFFSET * 2
        val lines = (options.chatHeightFocused().get() * 160 + 20).toInt() / WindowPlacement.LINE_HEIGHT
        val height = lines * WindowPlacement.LINE_HEIGHT
        return WindowPlacement().also { it.place(Area(0, screenHeight - 40 - height, width, height), screenWidth, screenHeight) }
    }

    fun claims(info: MessageInfo): Boolean = Noisegate.config.enabled && windows.any { it.claims(info) }

    /** Has to be called when the messages or the selected tab have changed. */
    @JvmStatic
    fun onHistoryChanged() = allWindows().forEach { it.invalidate() }

    private fun allWindows(): List<Window> = listOfNotNull(mainWindow) + windows

    /** Called by ChatComponentMixin after or instead of Minecraft's own chat. */
    @JvmStatic
    fun draw(graphics: GuiGraphicsExtractor) {
        if (!Noisegate.config.enabled) return
        val focused = Minecraft.getInstance().gui.screen() is ChatScreen
        allWindows().forEach { it.draw(graphics, focused) }
        if (focused && isMovable()) drawHandles(graphics)
    }

    /** Called by ChatComponentMixin when the game looks for the text under the mouse. */
    @JvmStatic
    fun collectClickable(collector: ActiveTextCollector) {
        if (Noisegate.config.enabled) allWindows().forEach { it.collectClickable(collector) }
    }

    /** Scrolls the window under the mouse. Returns false if there is none. */
    fun scrollAt(x: Double, y: Double, amount: Int): Boolean {
        if (!Noisegate.config.enabled) return false
        val window = windows.lastOrNull { it.area().contains(x, y) } ?: return false
        window.scrollBy(amount)
        return true
    }

    /** Called by ChatComponentMixin when the game scrolls the main chat with the mouse wheel or the keyboard. */
    @JvmStatic
    fun scrollMainChat(amount: Int) {
        mainWindow?.scrollBy(amount)
    }

    /** Where a window can be grabbed: [title] moves it, [corner] changes its size. */
    class Handles(val title: Area, val corner: Area)

    /** Whether windows can be moved in the open chat. */
    fun isMovable(): Boolean = Noisegate.config.enabled && !Noisegate.config.layoutLocked

    fun handlesOf(placement: WindowPlacement, isMainChat: Boolean): Handles {
        val screen = Minecraft.getInstance().window
        val area = placement.areaOn(screen.guiScaledWidth, screen.guiScaledHeight)
        val layout = WindowLayout(area, screen.guiScaledHeight, showsTitle = true, mayHang = !isMainChat)
        // Minecraft's own chat has no title, so a small one is put above it.
        val title = if (isMainChat && mainWindow == null) {
            Area(area.x, area.y - WindowLayout.TITLE_HEIGHT, GRIP_WIDTH, WindowLayout.TITLE_HEIGHT)
        } else {
            layout.title ?: area
        }
        return Handles(title, Area(area.right - CORNER, area.bottom - CORNER, CORNER, CORNER))
    }

    /** Frames and corners show what can be moved. */
    private fun drawHandles(graphics: GuiGraphicsExtractor) {
        val screen = Minecraft.getInstance().window
        if (mainWindow == null) {
            val placement = defaultMainPlacement(screen.guiScaledWidth, screen.guiScaledHeight)
            val title = handlesOf(placement, isMainChat = true).title
            graphics.fill(title.x, title.y, title.right, title.bottom, Theme.dark(Noisegate.config.mainChatColor))
            val font = Minecraft.getInstance().font
            val name = font.plainSubstrByWidth(Noisegate.text("main_chat").string, title.width - 8)
            graphics.text(font, name, title.x + 4, title.y + 2, Theme.opaque(Noisegate.config.mainChatColor), false)
        }
        val moved = listOfNotNull(Noisegate.config.mainChat?.let { it to Noisegate.config.mainChatColor }) +
            Noisegate.config.tabs.filter { it.enabled }.mapNotNull { tab -> tab.window?.let { it to tab.color } }
        for ((placement, color) in moved) {
            val area = placement.areaOn(screen.guiScaledWidth, screen.guiScaledHeight)
            val line = (color and 0xFFFFFF) or HANDLE_ALPHA
            graphics.fill(area.x, area.y, area.right, area.y + 1, line)
            graphics.fill(area.x, area.bottom - 1, area.right, area.bottom, line)
            graphics.fill(area.x, area.y, area.x + 1, area.bottom, line)
            graphics.fill(area.right - 1, area.y, area.right, area.bottom, line)
            graphics.fill(area.right - CORNER, area.bottom - CORNER, area.right, area.bottom, Theme.opaque(color))
        }
    }

    private fun fading(age: Long): Double = ((VISIBLE_MILLIS - age) / FADE_MILLIS).coerceIn(0.0, 1.0)

    private fun alpha(opacity: Double): Int = (opacity * 255).toInt().coerceIn(0, 255) shl 24
}

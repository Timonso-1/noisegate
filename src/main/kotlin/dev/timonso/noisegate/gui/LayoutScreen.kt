package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.compat.VersionedScreen
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.Snapping
import dev.timonso.noisegate.core.WindowPlacement
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import kotlin.math.roundToInt

/** Moves and resizes the chat windows with the mouse while the game stays visible. */
class LayoutScreen(private val parent: Screen?) : VersionedScreen(text("layout.title")) {

    /** Something that can be moved. The main chat has no [tab]. */
    private class Item(val name: String, val color: Int, val placement: WindowPlacement, val tab: ChatTab?)

    /** The window that is being changed. [offsetX] and [offsetY] are the distance to the grabbed point. */
    private class Drag(val item: Item, val resizing: Boolean, val offsetX: Double, val offsetY: Double)

    private var drag: Drag? = null

    override val blursGame: Boolean get() = false

    private var items = emptyList<Item>()

    /** The main chat comes first, so the windows are above it and can be grabbed there. */
    private fun collectItems(): List<Item> {
        val mainPlacement = Noisegate.config.mainChat ?: ChatWindows.defaultMainPlacement(width, height)
        val mainChat = Item(text("main_chat").string, Noisegate.config.mainChatColor, mainPlacement, null)
        return listOf(mainChat) + Noisegate.config.tabs.filter { it.enabled }.mapNotNull { tab ->
            tab.window?.let { Item(tab.name, tab.color, it, tab) }
        }
    }

    override fun init() {
        items = collectItems()
        val y = height / 2 + 18
        val addButton = FlatButton(width / 2 - 92, y, 100, 16, text("layout.add"), Icon.ADD, ButtonStyle.PRIMARY, onClick = ::addWindow)
        addRenderableWidget(addButton)
        addRenderableWidget(FlatButton(width / 2 + 12, y, 80, 16, CommonComponents.GUI_DONE, onClick = ::onClose))
    }

    private fun addWindow() {
        val draft = ChatTab(window = WindowPlacement(x = 0.5, y = 0.2))
        edit(draft) { Noisegate.config.tabs.add(it) }
    }

    private fun edit(draft: ChatTab, store: (ChatTab) -> Unit) {
        minecraft.gui.setScreen(
            TabEditorScreen(this, draft) { saved ->
                store(saved)
                Noisegate.saveAndApply()
            },
        )
    }

    private fun resetMainChat() {
        Noisegate.config.mainChat = null
        Noisegate.saveAndApply()
        items = collectItems()
    }

    private fun areaOf(placement: WindowPlacement): Area = placement.areaOn(width, height)

    private fun isOnHandle(area: Area, x: Double, y: Double): Boolean =
        x >= area.right - HANDLE_SIZE && y >= area.bottom - HANDLE_SIZE

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true

        val item = items.lastOrNull { areaOf(it.placement).contains(event.x(), event.y()) } ?: return false
        val area = areaOf(item.placement)
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (item.tab == null) {
                resetMainChat()
            } else {
                val index = Noisegate.config.tabs.indexOfFirst { it === item.tab }
                edit(item.tab.duplicate()) { Noisegate.config.tabs[index] = it }
            }
        } else {
            val resizing = isOnHandle(area, event.x(), event.y())
            drag = if (resizing) {
                Drag(item, true, area.right - event.x(), area.bottom - event.y())
            } else {
                Drag(item, false, area.x - event.x(), area.y - event.y())
            }
        }
        return true
    }

    override fun mouseDragged(event: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean {
        val current = drag ?: return super.mouseDragged(event, deltaX, deltaY)
        val x = (event.x() + current.offsetX).roundToInt()
        val y = (event.y() + current.offsetY).roundToInt()
        val placement = current.item.placement
        val area = areaOf(placement)

        val changed = if (current.resizing) {
            val newWidth = (x - area.x).coerceIn(WindowPlacement.MIN_WIDTH, width - area.x)
            area.copy(width = newWidth, height = (y - area.y).coerceIn(WindowPlacement.LINE_HEIGHT, height - area.y))
        } else {
            val others = items.map { it.placement }.filter { it !== placement }.map(::areaOf)
            Snapping.snap(area.copy(x = x, y = y), others, width, height)
        }
        placement.place(changed, width, height)
        if (current.item.tab == null && Noisegate.config.mainChat == null) {
            // From now on the mod draws the main chat, so it follows the mouse.
            Noisegate.config.mainChat = placement
            Noisegate.saveAndApply()
        }
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        if (drag != null) {
            drag = null
            Noisegate.saveAndApply()
            return true
        }
        return super.mouseReleased(event)
    }

    override fun drawBelowWidgets(graphics: GuiGraphicsExtractor) {
        for (item in items) {
            val area = areaOf(item.placement)
            val color = if (drag?.item === item) Theme.TEXT else Theme.opaque(item.color)
            graphics.fill(area.x, area.y, area.right, area.bottom, BOX)
            graphics.fill(area.x, area.y, area.right, area.y + 1, color)
            graphics.fill(area.x, area.bottom - 1, area.right, area.bottom, color)
            graphics.fill(area.x, area.y, area.x + 1, area.bottom, color)
            graphics.fill(area.right - 1, area.y, area.right, area.bottom, color)
            graphics.fill(area.right - HANDLE_SIZE, area.bottom - HANDLE_SIZE, area.right, area.bottom, color)

            val name = font.plainSubstrByWidth(item.name, area.width - 8)
            graphics.text(font, name, area.x + (area.width - font.width(name)) / 2, area.y + (area.height - 8) / 2, Theme.TEXT, true)
        }
        val hint = text("layout.hint")
        graphics.fillFramed(width / 2 - 98, height / 2 - 20, 196, 60, Theme.PANEL, Theme.BORDER)
        font.split(hint, 184).take(3).forEachIndexed { index, line ->
            graphics.text(font, line, width / 2 - 92, height / 2 - 14 + index * 9, Theme.TEXT, false)
        }
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    private companion object {
        const val HANDLE_SIZE = 7
        const val BOX = 0xA0101820.toInt()
    }
}

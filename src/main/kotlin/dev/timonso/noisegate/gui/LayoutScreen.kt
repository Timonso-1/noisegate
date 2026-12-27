package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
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

    /** The window that is being changed. [offsetX] and [offsetY] are the distance to the grabbed point. */
    private class Drag(val placement: WindowPlacement, val resizing: Boolean, val offsetX: Double, val offsetY: Double)

    private var drag: Drag? = null

    override val blursGame: Boolean get() = false

    private val windowTabs: List<ChatTab> get() = Noisegate.config.tabs.filter { it.window != null }

    override fun init() {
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

    private fun areaOf(placement: WindowPlacement): Area = placement.areaOn(width, height)

    private fun isOnHandle(area: Area, x: Double, y: Double): Boolean =
        x >= area.right - HANDLE_SIZE && y >= area.bottom - HANDLE_SIZE

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true

        val tab = windowTabs.lastOrNull { areaOf(it.window!!).contains(event.x(), event.y()) } ?: return false
        val placement = tab.window!!
        val area = areaOf(placement)
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            val index = Noisegate.config.tabs.indexOfFirst { it === tab }
            edit(tab.duplicate()) { Noisegate.config.tabs[index] = it }
        } else {
            val resizing = isOnHandle(area, event.x(), event.y())
            drag = if (resizing) {
                Drag(placement, true, area.right - event.x(), area.bottom - event.y())
            } else {
                Drag(placement, false, area.x - event.x(), area.y - event.y())
            }
        }
        return true
    }

    override fun mouseDragged(event: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean {
        val current = drag ?: return super.mouseDragged(event, deltaX, deltaY)
        val x = (event.x() + current.offsetX).roundToInt()
        val y = (event.y() + current.offsetY).roundToInt()
        val area = areaOf(current.placement)

        val changed = if (current.resizing) {
            val newWidth = (x - area.x).coerceIn(WindowPlacement.MIN_WIDTH, width - area.x)
            area.copy(width = newWidth, height = (y - area.y).coerceIn(WindowPlacement.LINE_HEIGHT, height - area.y))
        } else {
            val others = windowTabs.mapNotNull { it.window }.filter { it !== current.placement }.map(::areaOf)
            Snapping.snap(area.copy(x = x, y = y), others, width, height)
        }
        current.placement.place(changed, width, height)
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
        for (tab in windowTabs) {
            val area = areaOf(tab.window!!)
            val color = if (drag?.placement === tab.window) Theme.TEXT else Theme.ACCENT
            graphics.fill(area.x, area.y, area.right, area.bottom, BOX)
            graphics.fill(area.x, area.y, area.right, area.y + 1, color)
            graphics.fill(area.x, area.bottom - 1, area.right, area.bottom, color)
            graphics.fill(area.x, area.y, area.x + 1, area.bottom, color)
            graphics.fill(area.right - 1, area.y, area.right, area.bottom, color)
            graphics.fill(area.right - HANDLE_SIZE, area.bottom - HANDLE_SIZE, area.right, area.bottom, color)

            val name = font.plainSubstrByWidth(tab.name, area.width - 8)
            graphics.text(font, name, area.x + (area.width - font.width(name)) / 2, area.y + (area.height - 8) / 2, Theme.TEXT, true)
        }
        val hint = text(if (windowTabs.isEmpty()) "layout.empty" else "layout.hint")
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

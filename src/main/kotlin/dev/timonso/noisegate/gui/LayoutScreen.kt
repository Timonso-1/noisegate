package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.compat.VersionedScreen
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.WindowPlacement
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/** Moves and resizes the chat windows with the mouse while the game stays visible. */
class LayoutScreen(private val parent: Screen?) : VersionedScreen(text("layout.title")) {

    private var drag: WindowDrag? = null

    override val blursGame: Boolean get() = false

    private var items = emptyList<MovableWindow>()

    /** A small bar at the top, so the middle of the screen stays free. */
    override fun init() {
        items = MovableWindow.all(width, height)
        val addLabel = text("layout.add")
        val addWidth = FlatButton.widthFor(addLabel, hasIcon = true)
        val x = (width - barWidth(addWidth)) / 2 + 3
        addRenderableWidget(FlatButton(x, BAR_TOP + 3, addWidth, 16, addLabel, Icon.ADD, ButtonStyle.PRIMARY, onClick = ::addWindow))
        val help = FlatButton(x + addWidth + 3, BAR_TOP + 3, HELP_WIDTH, 16, Component.literal("?"), onClick = {})
        addRenderableWidget(help.withTooltip(text("layout.hint")))
        addRenderableWidget(
            FlatButton(x + addWidth + HELP_WIDTH + 6, BAR_TOP + 3, DONE_WIDTH, 16, CommonComponents.GUI_DONE, onClick = ::onClose),
        )
    }

    private fun barWidth(addWidth: Int): Int = addWidth + HELP_WIDTH + DONE_WIDTH + 12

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
        items = MovableWindow.all(width, height)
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
            drag = WindowDrag(item, isOnHandle(area, event.x(), event.y()), event.x(), event.y(), width, height)
        }
        return true
    }

    override fun mouseDragged(event: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean {
        val current = drag ?: return super.mouseDragged(event, deltaX, deltaY)
        if (current.moveTo(event.x(), event.y(), items)) Noisegate.saveAndApply()
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        val current = drag
        if (current != null) {
            drag = null
            current.drop(event.x(), event.y(), items)
            Noisegate.saveAndApply()
            // Windows may share a place now.
            items = MovableWindow.all(width, height)
            return true
        }
        return super.mouseReleased(event)
    }

    override fun drawBelowWidgets(graphics: GuiGraphicsExtractor) {
        for (item in items) {
            val area = areaOf(item.placement)
            val color = if (drag?.window === item) Theme.TEXT else Theme.opaque(item.color)
            graphics.fill(area.x, area.y, area.right, area.bottom, BOX)
            graphics.fill(area.x, area.y, area.right, area.y + 1, color)
            graphics.fill(area.x, area.bottom - 1, area.right, area.bottom, color)
            graphics.fill(area.x, area.y, area.x + 1, area.bottom, color)
            graphics.fill(area.right - 1, area.y, area.right, area.bottom, color)
            graphics.fill(area.right - HANDLE_SIZE, area.bottom - HANDLE_SIZE, area.right, area.bottom, color)

            val name = font.plainSubstrByWidth(item.name, area.width - 8)
            graphics.text(font, name, area.x + (area.width - font.width(name)) / 2, area.y + (area.height - 8) / 2, Theme.TEXT, true)
        }
        val addWidth = FlatButton.widthFor(text("layout.add"), hasIcon = true)
        graphics.fillFramed((width - barWidth(addWidth)) / 2, BAR_TOP, barWidth(addWidth), 22, Theme.PANEL, Theme.BORDER)
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    private companion object {
        const val HANDLE_SIZE = 7
        const val BOX = 0xA0101820.toInt()
        const val BAR_TOP = 4
        const val HELP_WIDTH = 16
        const val DONE_WIDTH = 60
    }
}

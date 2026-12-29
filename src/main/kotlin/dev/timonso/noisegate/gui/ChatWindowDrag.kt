package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.WindowPlacement
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.gui.screens.ChatScreen

/**
 * Moves and resizes windows right in the open chat, as long as they are not locked.
 * A click on a tab of a shared box shows that window, pulling the tab out gives it its own place again.
 */
class ChatWindowDrag(private val screen: ChatScreen) {
    private class PressedTab(val key: String, val placement: WindowPlacement, val title: Area, val x: Double, val y: Double)

    private var drag: WindowDrag? = null
    private var pressed: PressedTab? = null

    /** Returns false if a window was grabbed, so nothing else reacts to the click. */
    fun allowClick(x: Double, y: Double, button: Int): Boolean {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !Noisegate.config.enabled) return true
        // Buttons of the chat stay usable even if a window lies below them.
        if (Screens.getWidgets(screen).any { it.isMouseOver(x, y) }) return true

        // Tabs can be chosen even if the windows are locked.
        val tab = ChatWindows.tabAt(x, y)
        if (tab != null) {
            val (window, title) = tab
            ChatWindows.select(window.key)
            pressed = PressedTab(window.key, window.placement, title, x, y)
            return false
        }
        if (!ChatWindows.isMovable()) return true

        for (window in MovableWindow.all(screen.width, screen.height).asReversed()) {
            val handles = ChatWindows.handlesOf(window.placement, isMainChat = window.tab == null)
            val resizing = handles.corner.contains(x, y)
            if (resizing || handles.title.contains(x, y)) {
                drag = WindowDrag(window, resizing, x, y, screen.width, screen.height)
                return false
            }
        }
        return true
    }

    fun allowDrag(x: Double, y: Double): Boolean {
        pressed?.let { tab ->
            if (!ChatWindows.isMovable() || isNear(tab.title, x, y)) return false
            pullOut(tab)
        }
        val current = drag ?: return true
        if (current.moveTo(x, y, MovableWindow.all(screen.width, screen.height))) Noisegate.rebuildWindows()
        return false
    }

    fun allowRelease(x: Double, y: Double): Boolean {
        if (pressed != null) {
            pressed = null
            return false
        }
        val current = drag ?: return true
        drag = null
        current.drop(x, y, MovableWindow.all(screen.width, screen.height))
        Noisegate.save()
        Noisegate.rebuildWindows()
        return false
    }

    private fun isNear(area: Area, x: Double, y: Double): Boolean =
        x >= area.x - PULL && x < area.right + PULL && y >= area.y - PULL && y < area.bottom + PULL

    /** From now on the window of this tab is dragged alone. */
    private fun pullOut(tab: PressedTab) {
        pressed = null
        val window = if (tab.key == ChatWindows.MAIN_KEY) {
            MovableWindow(tab.key, Noisegate.config.mainChatColor, tab.placement, null)
        } else {
            val chatTab = Noisegate.config.tabs.firstOrNull { it.window === tab.placement } ?: return
            MovableWindow(chatTab.name, chatTab.color, tab.placement, chatTab)
        }
        drag = WindowDrag(window, resizing = false, tab.x, tab.y, screen.width, screen.height)
    }

    private companion object {
        /** How far a tab has to be pulled away from the title until it leaves the box. */
        const val PULL = 8
    }
}

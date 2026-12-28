package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.ChatWindows
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.gui.screens.ChatScreen

/** Moves and resizes windows right in the open chat, as long as they are not locked. */
class ChatWindowDrag(private val screen: ChatScreen) {
    private var drag: WindowDrag? = null

    /** Returns false if a window was grabbed, so nothing else reacts to the click. */
    fun allowClick(x: Double, y: Double, button: Int): Boolean {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !ChatWindows.isMovable()) return true
        // Buttons of the chat stay usable even if a window lies below them.
        if (Screens.getWidgets(screen).any { it.isMouseOver(x, y) }) return true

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
        val current = drag ?: return true
        if (current.moveTo(x, y, MovableWindow.all(screen.width, screen.height))) Noisegate.rebuildWindows()
        return false
    }

    fun allowRelease(): Boolean {
        if (drag == null) return true
        drag = null
        Noisegate.save()
        return false
    }
}

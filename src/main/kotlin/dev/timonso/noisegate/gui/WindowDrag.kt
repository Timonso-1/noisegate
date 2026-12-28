package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.Snapping
import dev.timonso.noisegate.core.WindowPlacement
import kotlin.math.roundToInt

/** Something that can be moved. The main chat has no [tab]. */
class MovableWindow(val name: String, val color: Int, val placement: WindowPlacement, val tab: ChatTab?) {
    companion object {
        /** The main chat comes first, so the windows are above it and can be grabbed there. */
        fun all(screenWidth: Int, screenHeight: Int): List<MovableWindow> {
            val config = Noisegate.config
            val mainPlacement = config.mainChat ?: ChatWindows.defaultMainPlacement(screenWidth, screenHeight)
            val name = Noisegate.text("main_chat").string
            return listOf(MovableWindow(name, config.mainChatColor, mainPlacement, null)) +
                config.tabs.filter { it.enabled }.mapNotNull { tab ->
                    tab.window?.let { MovableWindow(tab.name, tab.color, it, tab) }
                }
        }
    }
}

/** A window that is being moved or resized with the mouse, starting at [mouseX] and [mouseY]. */
class WindowDrag(
    val window: MovableWindow, private val resizing: Boolean,
    mouseX: Double, mouseY: Double, private val screenWidth: Int, private val screenHeight: Int,
) {
    private val start = window.placement.areaOn(screenWidth, screenHeight)

    // The distance to the grabbed point, so the window does not jump.
    private val offsetX = (if (resizing) start.right else start.x) - mouseX
    private val offsetY = (if (resizing) start.bottom else start.y) - mouseY

    /** Follows the mouse. Returns true if the main chat was moved for the first time. */
    fun moveTo(mouseX: Double, mouseY: Double, others: List<MovableWindow>): Boolean {
        val x = (mouseX + offsetX).roundToInt()
        val y = (mouseY + offsetY).roundToInt()
        val placement = window.placement
        val area = placement.areaOn(screenWidth, screenHeight)

        val changed = if (resizing) {
            val width = (x - area.x).coerceIn(WindowPlacement.MIN_WIDTH, screenWidth - area.x)
            area.copy(width = width, height = (y - area.y).coerceIn(WindowPlacement.LINE_HEIGHT, screenHeight - area.y))
        } else {
            Snapping.snap(area.copy(x = x, y = y), areasOf(others), screenWidth, screenHeight)
        }
        placement.place(changed, screenWidth, screenHeight)

        if (window.tab != null || Noisegate.config.mainChat != null) return false
        // From now on the mod draws the main chat, so it follows the mouse.
        Noisegate.config.mainChat = placement
        return true
    }

    private fun areasOf(others: List<MovableWindow>): List<Area> =
        others.filter { it.placement !== window.placement }.map { it.placement.areaOn(screenWidth, screenHeight) }
}

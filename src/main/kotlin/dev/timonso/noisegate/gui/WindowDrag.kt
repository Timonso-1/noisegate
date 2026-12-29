package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.Snapping
import dev.timonso.noisegate.core.WindowGroups
import dev.timonso.noisegate.core.WindowPlacement
import kotlin.math.roundToInt

/** Something that can be moved. The main chat has no [tab]. */
class MovableWindow(
    val name: String, val color: Int, val placement: WindowPlacement, val tab: ChatTab?,
    /** The other windows in the same place. They move along. */
    val mates: List<WindowPlacement> = emptyList(),
) {
    companion object {
        /** The main chat comes first, so the windows are above it and can be grabbed there. */
        fun all(screenWidth: Int, screenHeight: Int): List<MovableWindow> {
            val config = Noisegate.config
            val mainPlacement = config.mainChat ?: ChatWindows.defaultMainPlacement(screenWidth, screenHeight)
            val name = Noisegate.text("main_chat").string
            val windows = config.tabs.filter { it.enabled && it.window != null }
            return listOf(MovableWindow(name, config.mainChatColor, mainPlacement, null)) +
                WindowGroups.of(windows) { it.window!! }.map { group ->
                    val front = ChatWindows.frontOf(group) { it.name }
                    val mates = group.filter { it !== front }.map { it.window!! }
                    MovableWindow(group.joinToString(" | ") { it.name }, front.color, front.window!!, front, mates)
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

    private var hasMoved = false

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
        hasMoved = hasMoved || changed != area
        placement.place(changed, screenWidth, screenHeight)
        window.mates.forEach { it.takeOver(placement) }

        if (window.tab != null || Noisegate.config.mainChat != null) return false
        // From now on the mod draws the main chat, so it follows the mouse.
        Noisegate.config.mainChat = placement
        return true
    }

    /** Dropping a window onto the title of another one puts them into one box with tabs. */
    fun drop(mouseX: Double, mouseY: Double, others: List<MovableWindow>) {
        val tab = window.tab ?: return
        if (resizing || !hasMoved) return
        val target = others.lastOrNull {
            it.tab != null && !isDragged(it) &&
                ChatWindows.handlesOf(it.placement, isMainChat = false).title.contains(mouseX, mouseY)
        } ?: return
        // A copy first, because the target may be one of the objects that change.
        val place = target.placement.copy()
        window.placement.takeOver(place)
        window.mates.forEach { it.takeOver(place) }
        ChatWindows.select(tab.name)
    }

    private fun isDragged(other: MovableWindow): Boolean =
        other.placement === window.placement || window.mates.any { it === other.placement }

    private fun areasOf(others: List<MovableWindow>): List<Area> =
        others.filterNot(::isDragged).map { it.placement.areaOn(screenWidth, screenHeight) }
}

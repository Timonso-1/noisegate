package dev.timonso.noisegate.core

import kotlin.math.abs
import kotlin.math.roundToInt

/** A rectangle on the screen in GUI pixels. */
data class Area(val x: Int, val y: Int, val width: Int, val height: Int) {
    val right: Int get() = x + width
    val bottom: Int get() = y + height

    fun contains(pointX: Double, pointY: Double): Boolean =
        pointX >= x && pointX < right && pointY >= y && pointY < bottom

    fun overlaps(other: Area): Boolean = x < other.right && other.x < right && y < other.bottom && other.y < bottom
}

/**
 * Position and size of a chat window. [x] and [y] go from 0 (left, top) to 1 (right, bottom),
 * so a window at the right edge stays there when the size of the game changes.
 */
data class WindowPlacement(
    var x: Double = 1.0,
    var y: Double = 0.4,
    var width: Int = 220,
    var lines: Int = 8,
) {
    fun areaOn(screenWidth: Int, screenHeight: Int): Area {
        val areaWidth = width.coerceIn(MIN_WIDTH, screenWidth.coerceAtLeast(MIN_WIDTH))
        val areaHeight = lines.coerceIn(1, (screenHeight / LINE_HEIGHT).coerceAtLeast(1)) * LINE_HEIGHT
        return Area(
            x = (x.coerceIn(0.0, 1.0) * (screenWidth - areaWidth)).roundToInt(),
            y = (y.coerceIn(0.0, 1.0) * (screenHeight - areaHeight)).roundToInt(),
            width = areaWidth,
            height = areaHeight,
        )
    }

    /** Takes over the place of [other], so both windows share it. */
    fun takeOver(other: WindowPlacement) {
        x = other.x
        y = other.y
        width = other.width
        lines = other.lines
    }

    /** Takes over the position and size of [area]. */
    fun place(area: Area, screenWidth: Int, screenHeight: Int) {
        width = area.width.coerceAtLeast(MIN_WIDTH)
        lines = (area.height.toDouble() / LINE_HEIGHT).roundToInt().coerceAtLeast(1)
        x = fraction(area.x, screenWidth - width)
        y = fraction(area.y, screenHeight - lines * LINE_HEIGHT)
    }

    private fun fraction(position: Int, freeSpace: Int): Double =
        if (freeSpace <= 0) 0.0 else (position.toDouble() / freeSpace).coerceIn(0.0, 1.0)

    companion object {
        const val LINE_HEIGHT = 9
        const val MIN_WIDTH = 60
    }
}

/**
 * Divides a window into its text and, while the chat is open, a title above it.
 * The text stands on the bottom edge, so new messages appear there wherever the window is.
 */
class WindowLayout(area: Area, showsTitle: Boolean) {
    val title: Area?
    val text: Area

    init {
        val fitsInside = area.height >= TITLE_HEIGHT + WindowPlacement.LINE_HEIGHT
        when {
            !showsTitle -> {
                title = null
                text = area
            }
            fitsInside -> {
                title = area.copy(height = TITLE_HEIGHT)
                text = area.copy(y = area.y + TITLE_HEIGHT, height = area.height - TITLE_HEIGHT)
            }
            else -> {
                // At the very top of the screen there is only room below.
                title = area.copy(y = if (area.y >= TITLE_HEIGHT) area.y - TITLE_HEIGHT else area.bottom, height = TITLE_HEIGHT)
                text = area
            }
        }
    }

    val lines: Int get() = text.height / WindowPlacement.LINE_HEIGHT

    companion object {
        const val TITLE_HEIGHT = 12
    }
}

/** Moves windows to the edges of the screen and of other windows when they are close. */
object Snapping {
    private const val DISTANCE = 5

    fun snap(area: Area, others: List<Area>, screenWidth: Int, screenHeight: Int): Area {
        val moveX = nearest(area.x, area.right, listOf(0, screenWidth) + others.flatMap { listOf(it.x, it.right) })
        val moveY = nearest(area.y, area.bottom, listOf(0, screenHeight) + others.flatMap { listOf(it.y, it.bottom) })
        return area.copy(x = area.x + moveX, y = area.y + moveY)
    }

    /** The smallest move that puts [start] or [end] onto one of the [edges], 0 if none is close. */
    private fun nearest(start: Int, end: Int, edges: List<Int>): Int =
        edges.flatMap { listOf(it - start, it - end) }.filter { abs(it) <= DISTANCE }.minByOrNull { abs(it) } ?: 0
}

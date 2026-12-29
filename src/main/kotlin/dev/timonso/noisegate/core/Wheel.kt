package dev.timonso.noisegate.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** The deck as a wheel: [SLOTS] parts of a ring, the first one at the top, then clockwise. */
object Wheel {
    const val SLOTS = 8
    private const val STEP = 2 * PI / SLOTS

    /** A part of one line of pixels, measured from the middle. [rim] marks the outer edge. */
    data class Span(val y: Int, val left: Int, val right: Int, val slot: Int, val rim: Boolean)

    fun pages(buttons: Int): Int = ((buttons + SLOTS - 1) / SLOTS).coerceAtLeast(1)

    /** The part in this direction from the middle, or null while still in the middle. */
    fun slotAt(dx: Double, dy: Double, inner: Double): Int? =
        if (hypot(dx, dy) < inner) null else slotFor(angle(dx, dy))

    /** The middle of a part at this distance from the middle of the wheel. */
    fun centerOf(slot: Int, radius: Double): Pair<Int, Int> =
        (sin(slot * STEP) * radius).roundToInt() to (-cos(slot * STEP) * radius).roundToInt()

    /** The ring as lines of pixels, with a small gap between the parts. */
    fun spans(outer: Int, inner: Int): List<Span> = buildList {
        for (y in -outer until outer) {
            var start = 0
            var current: Pair<Int, Boolean>? = null
            for (x in -outer..outer) {
                val pixel = if (x < outer) pixelAt(x + 0.5, y + 0.5, outer, inner) else null
                if (pixel == current) continue
                current?.let { add(Span(y, start, x, it.first, it.second)) }
                current = pixel
                start = x
            }
        }
    }

    private fun pixelAt(x: Double, y: Double, outer: Int, inner: Int): Pair<Int, Boolean>? {
        val distance = hypot(x, y)
        if (distance > outer || distance < inner) return null
        val angle = angle(x, y)
        val slot = slotFor(angle)
        // How far it is from the middle of the part to this pixel, seen as an angle.
        val off = abs(angle - slot * STEP).let { if (it > PI) 2 * PI - it else it }
        if ((STEP / 2 - off) * distance < 1.0) return null
        return slot to (distance > outer - RIM)
    }

    /** 0 at the top, growing clockwise up to a full turn. */
    private fun angle(x: Double, y: Double): Double = (atan2(x, -y) + 2 * PI) % (2 * PI)

    private fun slotFor(angle: Double): Int = floor((angle + STEP / 2) / STEP).toInt() % SLOTS

    private const val RIM = 3
}

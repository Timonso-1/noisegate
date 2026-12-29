package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WheelTest {

    @Test
    fun countsThePartsClockwiseFromTheTop() {
        assertEquals(0, Wheel.slotAt(0.0, -50.0, 20.0))
        assertEquals(2, Wheel.slotAt(50.0, 0.0, 20.0))
        assertEquals(4, Wheel.slotAt(0.0, 50.0, 20.0))
        assertEquals(6, Wheel.slotAt(-50.0, 0.0, 20.0))
        assertEquals(0, Wheel.slotAt(-5.0, -50.0, 20.0))
    }

    @Test
    fun nothingIsChosenInTheMiddle() {
        assertNull(Wheel.slotAt(5.0, 5.0, 20.0))
    }

    @Test
    fun drawsEveryPartInsideTheRing() {
        val spans = Wheel.spans(60, 24)
        assertEquals((0 until Wheel.SLOTS).toSet(), spans.map { it.slot }.toSet())
        assertTrue(spans.all { it.left >= -60 && it.right <= 60 && it.left < it.right })
        for (slot in 0 until Wheel.SLOTS) {
            val (x, y) = Wheel.centerOf(slot, 42.0)
            assertTrue(spans.any { it.slot == slot && it.y == y && x >= it.left && x < it.right })
        }
    }

    @Test
    fun startsANewPageAfterEightButtons() {
        assertEquals(1, Wheel.pages(0))
        assertEquals(1, Wheel.pages(8))
        assertEquals(2, Wheel.pages(9))
    }
}

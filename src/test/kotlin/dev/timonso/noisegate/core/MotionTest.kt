package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MotionTest {
    private var now = 0L
    private val motion = Motion { now }

    @Test
    fun `a value glides to its target`() {
        assertEquals(0f, motion.towards("a", 0f))
        now += 16
        val first = motion.towards("a", 1f)
        assertTrue(first > 0f && first < 1f)
        repeat(30) {
            now += 16
            motion.towards("a", 1f)
        }
        assertEquals(1f, motion.towards("a", 1f))
    }

    @Test
    fun `a value that was not asked for in a while starts at its target`() {
        motion.towards("a", 0f)
        now += 1000
        assertEquals(1f, motion.towards("a", 1f))
    }

    @Test
    fun `colours are mixed in every channel`() {
        assertEquals(0xFF000000.toInt(), mixColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0f))
        assertEquals(0xFFFFFFFF.toInt(), mixColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 1f))
        assertEquals(0x80808080.toInt(), mixColors(0x00000000, 0xFFFFFFFF.toInt(), 0.5f))
    }
}

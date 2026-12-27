package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals

class RepeatDetectorTest {

    private var time = 0L
    private val detector = RepeatDetector { time }

    @Test
    fun countsRepeats() {
        assertEquals(1, detector.register("a", 10))
        assertEquals(1, detector.register("b", 10))
        assertEquals(2, detector.register("a", 10))
        assertEquals(3, detector.register("a", 10))
    }

    @Test
    fun startsOverAfterTheWindow() {
        detector.register("a", 10)
        time = 10_001
        assertEquals(1, detector.register("a", 10))
    }

    @Test
    fun clearForgetsEverything() {
        detector.register("a", 10)
        detector.clear()
        assertEquals(1, detector.register("a", 10))
    }
}

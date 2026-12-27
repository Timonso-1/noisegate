package dev.timonso.noisegate.core

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class TimestampTest {

    private val evening = LocalTime.of(21, 4, 33)

    @Test
    fun formats() {
        assertEquals("21:04", Timestamp.format(evening, twelveHours = false, seconds = false))
        assertEquals("21:04:33", Timestamp.format(evening, twelveHours = false, seconds = true))
        assertEquals("9:04 PM", Timestamp.format(evening, twelveHours = true, seconds = false))
        assertEquals("9:04:33 PM", Timestamp.format(evening, twelveHours = true, seconds = true))
    }

    @Test
    fun midnightAndNoonInTwelveHours() {
        assertEquals("12:05 AM", Timestamp.format(LocalTime.of(0, 5), twelveHours = true, seconds = false))
        assertEquals("12:05 PM", Timestamp.format(LocalTime.of(12, 5), twelveHours = true, seconds = false))
    }

    @Test
    fun hexColors() {
        assertEquals("#0A0B0C", HexColor.format(0x0A0B0C))
        assertEquals(0x2DD4BF, HexColor.parse("#2dd4bf"))
        assertEquals(0x2DD4BF, HexColor.parse(" 2DD4BF "))
        assertEquals(null, HexColor.parse("#2DD4B"))
        assertEquals(null, HexColor.parse("#GGGGGG"))
    }
}

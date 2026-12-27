package dev.timonso.noisegate.core

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Writes the time as it is shown in front of messages, such as 21:04 or 9:04:33 PM. */
object Timestamp {
    fun format(time: LocalTime, twelveHours: Boolean, seconds: Boolean): String {
        val clock = (if (twelveHours) "h:mm" else "HH:mm") + if (seconds) ":ss" else ""
        val pattern = if (twelveHours) "$clock a" else clock
        // English on purpose, other languages have long words instead of AM and PM.
        return time.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }
}

/** Converts colours from and to the notation #RRGGBB. */
object HexColor {
    private val NOTATION = Regex("#?([0-9a-fA-F]{6})")

    fun format(color: Int): String = "#%06X".format(color and 0xFFFFFF)

    /** Returns null if [text] is not a complete colour. */
    fun parse(text: String): Int? = NOTATION.matchEntire(text.trim())?.groupValues?.get(1)?.toInt(16)
}

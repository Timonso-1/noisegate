package dev.timonso.noisegate.gui

/** Colours of the interface as 0xAARRGGBB. */
object Theme {
    const val PANEL = 0xF2101012.toInt()
    const val HEADER = 0xFF1B1B1E.toInt()
    const val CARD = 0xFF19191C.toInt()
    const val CARD_HOVER = 0xFF29292E.toInt()
    const val FIELD = 0xFF000000.toInt()
    const val BORDER = 0xFF3B3B41.toInt()
    const val BORDER_LIGHT = 0xFF8A8A90.toInt()
    const val BUTTON = 0xFF55555A.toInt()
    const val BUTTON_HOVER = 0xFF6C6C72.toInt()

    /** Green, for switches, the most important button and highlighted icons. */
    const val ACCENT = 0xFF6BCB77.toInt()
    const val PRIMARY = 0xFF45754D.toInt()
    const val PRIMARY_HOVER = 0xFF548E5D.toInt()
    const val PRIMARY_BORDER = 0xFF7DB586.toInt()

    /** For titles and for what is selected. */
    const val GOLD = 0xFFFFB32E.toInt()
    const val DANGER = 0xFFFF6B6B.toInt()
    const val TEXT = 0xFFF0F0F0.toInt()
    const val TEXT_MUTED = 0xFF9C9CA3.toInt()
    const val TEXT_DISABLED = 0xFF5A5A60.toInt()

    /** The same colour, but invisible; the start of a fade. */
    fun transparent(color: Int): Int = color and 0xFFFFFF

    /** Choices for highlight rules, without alpha. */
    val HIGHLIGHT_COLORS = listOf(0x2DD4BF, 0x60A5FA, 0xA78BFA, 0xF472B6, 0xF87171, 0xFB923C, 0xFACC15, 0x4ADE80)

    /** Choices for the timestamp and for tabs: three greys and the highlight colours. */
    val TEXT_COLORS = listOf(0x555555, 0xAAAAAA, 0xFFFFFF) + HIGHLIGHT_COLORS

    fun opaque(rgb: Int): Int = rgb or (0xFF shl 24)

    /** A dark variant of a colour, used as the background of a selected tab. */
    fun dark(color: Int): Int {
        fun part(shift: Int): Int = ((color shr shift and 0xFF) * 35 / 100) shl shift
        return opaque(part(16) or part(8) or part(0))
    }

    /** The same colour, but only slightly visible. Used behind icons. */
    fun faint(color: Int): Int = (color and 0xFFFFFF) or (0x30 shl 24)
}

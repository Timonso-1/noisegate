package dev.timonso.noisegate.gui

/** Colours of the interface as 0xAARRGGBB. */
object Theme {
    const val PANEL = 0xF5131C26.toInt()
    const val SIDEBAR = 0xFF0C131B.toInt()
    const val CARD = 0xFF1B2733.toInt()
    const val CARD_HOVER = 0xFF223140.toInt()
    const val FIELD = 0xFF0C131B.toInt()
    const val BORDER = 0xFF2A3A49.toInt()
    const val BUTTON = 0xFF263747.toInt()
    const val BUTTON_HOVER = 0xFF32485C.toInt()
    const val ACCENT = 0xFF2DD4BF.toInt()
    const val ACCENT_HOVER = 0xFF5EEAD4.toInt()
    const val ACCENT_DARK = 0xFF134E4A.toInt()
    const val ON_ACCENT = 0xFF06251F.toInt()
    const val DANGER = 0xFFF87171.toInt()
    const val TEXT = 0xFFE6EDF3.toInt()
    const val TEXT_MUTED = 0xFF8B9BAA.toInt()
    const val TEXT_DISABLED = 0xFF4C5B69.toInt()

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

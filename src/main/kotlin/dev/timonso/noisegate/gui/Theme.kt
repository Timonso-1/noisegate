package dev.timonso.noisegate.gui

/** Colours of the interface as 0xAARRGGBB. */
object Theme {
    const val PANEL = 0xF0101820.toInt()
    const val PANEL_BORDER = 0xFF22313F.toInt()
    const val ROW = 0x14FFFFFF
    const val BUTTON = 0xFF1C2935.toInt()
    const val BUTTON_HOVER = 0xFF2A3C4C.toInt()
    const val ACCENT = 0xFF2DD4BF.toInt()
    const val ACCENT_DARK = 0xFF134E4A.toInt()
    const val DANGER = 0xFFF87171.toInt()
    const val TEXT = 0xFFE6EDF3.toInt()
    const val TEXT_MUTED = 0xFF8B9BAA.toInt()

    /** Choices for highlight rules, without alpha. */
    val HIGHLIGHT_COLORS = listOf(0x2DD4BF, 0x60A5FA, 0xA78BFA, 0xF472B6, 0xF87171, 0xFB923C, 0xFACC15, 0x4ADE80)

    fun opaque(rgb: Int): Int = rgb or (0xFF shl 24)
}

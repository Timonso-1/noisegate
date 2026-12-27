package dev.timonso.noisegate.gui

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

/** A filled rectangle without its corner pixels. */
fun GuiGraphicsExtractor.fillRounded(x: Int, y: Int, width: Int, height: Int, color: Int) {
    fill(x + 1, y, x + width - 1, y + 1, color)
    fill(x, y + 1, x + width, y + height - 1, color)
    fill(x + 1, y + height - 1, x + width - 1, y + height, color)
}

/** A rounded rectangle with a border of one pixel. */
fun GuiGraphicsExtractor.fillFramed(x: Int, y: Int, width: Int, height: Int, color: Int, border: Int) {
    fillRounded(x, y, width, height, border)
    fill(x + 1, y + 1, x + width - 1, y + height - 1, color)
}

/** Shortens [text] with an ellipsis if it is wider than [maxWidth]. */
fun Font.shorten(text: String, maxWidth: Int): String =
    if (width(text) <= maxWidth) text else plainSubstrByWidth(text, (maxWidth - width("…")).coerceAtLeast(0)) + "…"

package dev.timonso.noisegate.gui

import dev.timonso.noisegate.core.DeckButton
import dev.timonso.noisegate.core.Wheel
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor

/** Draws one page of the deck as a wheel, in the game and as preview in the settings. */
class WheelView(val centerX: Int, val centerY: Int, val outer: Int) {
    val inner = outer * 2 / 5
    private val spans = Wheel.spans(outer, inner)

    fun slotAt(x: Double, y: Double): Int? = Wheel.slotAt(x - centerX, y - centerY, inner.toDouble())

    /** Whether the point is on the ring itself, not only in the direction of a part. */
    fun isOnRing(x: Double, y: Double): Boolean =
        slotAt(x, y) != null && kotlin.math.hypot(x - centerX, y - centerY) <= outer

    /**
     * [buttons] are those of the page. [emptyText] marks the free parts, and [footer] is shown in the middle
     * below the name of the part that is pointed at.
     */
    fun draw(
        graphics: GuiGraphicsExtractor, buttons: List<DeckButton>, pointed: Int?,
        footer: String = "", emptyText: String = "",
    ) {
        for (span in spans) {
            val button = buttons.getOrNull(span.slot)
            val color = when {
                span.slot == pointed && span.rim && button != null -> Theme.opaque(button.color)
                span.slot == pointed -> POINTED
                span.rim && button != null -> Theme.faint(button.color)
                button == null -> EMPTY
                else -> FILL
            }
            graphics.fill(centerX + span.left, centerY + span.y, centerX + span.right, centerY + span.y + 1, color)
        }
        drawContent(graphics, buttons, emptyText)
        drawMiddle(graphics, pointed?.let(buttons::getOrNull), footer)
    }

    private fun drawContent(graphics: GuiGraphicsExtractor, buttons: List<DeckButton>, emptyText: String) {
        val font = Minecraft.getInstance().font
        val middle = (outer + inner) / 2.0
        val showsNames = outer >= NAMES_FROM
        for (slot in 0 until Wheel.SLOTS) {
            val (dx, dy) = Wheel.centerOf(slot, middle)
            val x = centerX + dx
            val y = centerY + dy
            val button = buttons.getOrNull(slot)
            if (button == null) {
                if (emptyText.isNotEmpty()) centered(graphics, emptyText, x, y - 4, Theme.TEXT_MUTED, outer)
                continue
            }
            DeckView.drawIcon(graphics, button.icon, x - Icon.SIZE / 2, y - if (showsNames) 12 else 8, Theme.opaque(button.color))
            if (showsNames) centered(graphics, font.shorten(button.label, outer / 2 - 4), x, y + 5, Theme.TEXT, outer)
        }
    }

    private fun drawMiddle(graphics: GuiGraphicsExtractor, button: DeckButton?, footer: String) {
        val width = 2 * inner - 6
        if (button != null) centered(graphics, button.label, centerX, centerY - 9, Theme.TEXT, width)
        if (footer.isNotEmpty()) centered(graphics, footer, centerX, centerY + 3, Theme.TEXT_MUTED, width)
    }

    private fun centered(graphics: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Int, maxWidth: Int) {
        val font = Minecraft.getInstance().font
        val shown = font.shorten(text, maxWidth)
        graphics.text(font, shown, x - font.width(shown) / 2, y, color, true)
    }

    private companion object {
        /** Smaller wheels only have room for the icons. */
        const val NAMES_FROM = 72
        const val FILL = 0xD019191C.toInt()
        const val EMPTY = 0x8019191C.toInt()
        const val POINTED = 0xE045454D.toInt()
    }
}

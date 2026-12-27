package dev.timonso.noisegate.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.network.chat.Component

/** A plain coloured button. [isOn] marks it as switched on or selected. */
open class FlatButton(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    label: Component,
    private val isOn: () -> Boolean = { false },
    private val textColor: Int = Theme.TEXT,
    onClick: () -> Unit,
) : Button(x, y, width, height, label, { onClick() }, DEFAULT_NARRATION) {

    fun withTooltip(text: Component): FlatButton {
        setTooltip(Tooltip.create(text))
        return this
    }

    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        val on = isOn()
        val background = when {
            on -> Theme.ACCENT_DARK
            active && isHoveredOrFocused -> Theme.BUTTON_HOVER
            else -> Theme.BUTTON
        }
        graphics.fill(x, y, x + width, y + height, background)
        if (on) graphics.fill(x, y + height - 1, x + width, y + height, Theme.ACCENT)

        val font = Minecraft.getInstance().font
        val color = if (!active) Theme.TEXT_MUTED else if (on) Theme.ACCENT else textColor
        val text = font.plainSubstrByWidth(message.string, width - 4)
        graphics.text(font, text, x + (width - font.width(text)) / 2, y + (height - 8) / 2, color, false)
    }
}

/** A small filled square to pick a colour. */
class ColorButton(
    x: Int,
    y: Int,
    size: Int,
    private val color: Int,
    private val isOn: () -> Boolean,
    onClick: () -> Unit,
) : FlatButton(x, y, size, size, Component.literal("#%06X".format(color)), isOn, onClick = onClick) {

    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        val border = if (isOn() || isHoveredOrFocused) Theme.TEXT else Theme.PANEL_BORDER
        graphics.fill(x, y, x + width, y + height, border)
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, Theme.opaque(color))
    }
}

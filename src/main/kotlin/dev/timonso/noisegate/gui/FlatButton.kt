package dev.timonso.noisegate.gui

import dev.timonso.noisegate.compat.VersionedButton
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.network.chat.Component

enum class ButtonStyle {
    NORMAL,

    /** The most important button of a screen. */
    PRIMARY,

    /** Only gets a background while the mouse is over it. */
    QUIET,
}

/** A button with a label, an [icon] or both. [isOn] marks it as switched on or selected. */
open class FlatButton(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    label: Component,
    private val icon: Icon? = null,
    private val style: ButtonStyle = ButtonStyle.NORMAL,
    private val isOn: () -> Boolean = { false },
    private val color: Int = Theme.TEXT,
    private val showLabel: Boolean = true,
    private val onColor: Int = Theme.ACCENT,
    onClick: () -> Unit,
) : VersionedButton(x, y, width, height, label, onClick) {

    protected val isPointedAt: Boolean get() = isHovered || isFocused

    /** Buttons whose icon changes override this. */
    protected open val currentIcon: Icon? get() = icon

    fun withTooltip(text: Component): FlatButton {
        setTooltip(Tooltip.create(text))
        return this
    }

    override fun draw(graphics: GuiGraphicsExtractor) {
        val on = isOn()
        val pointed = active && isPointedAt
        val background = when {
            on -> Theme.dark(onColor)
            style == ButtonStyle.PRIMARY && active -> if (pointed) Theme.ACCENT_HOVER else Theme.ACCENT
            pointed -> Theme.BUTTON_HOVER
            style == ButtonStyle.QUIET -> null
            else -> Theme.BUTTON
        }
        if (background != null) graphics.fillRounded(x, y, width, height, background)
        drawContent(
            graphics,
            when {
                !active -> Theme.TEXT_DISABLED
                on -> onColor
                style == ButtonStyle.PRIMARY -> Theme.ON_ACCENT
                else -> color
            },
        )
    }

    private fun drawContent(graphics: GuiGraphicsExtractor, contentColor: Int) {
        val font = Minecraft.getInstance().font
        val icon = currentIcon
        val iconWidth = if (icon != null) ICON_WIDTH else 0
        val text = if (showLabel) font.shorten(message.string, width - iconWidth - 4) else ""
        val gap = if (icon != null && text.isNotEmpty()) 3 else 0
        val start = x + (width - iconWidth - gap - font.width(text)) / 2

        icon?.draw(graphics, start - ICON_MARGIN, y + (height - Icon.SIZE) / 2, contentColor)
        graphics.text(font, text, start + iconWidth + gap, y + (height - 8) / 2, contentColor, false)
    }

    companion object {
        private const val ICON_MARGIN = 3
        private const val ICON_WIDTH = Icon.SIZE - 2 * ICON_MARGIN

        /** The width a button needs to show its label and icon completely. */
        fun widthFor(label: Component, hasIcon: Boolean = false): Int =
            Minecraft.getInstance().font.width(label.string) + 14 + if (hasIcon) ICON_WIDTH + 3 else 0
    }
}

/** An entry of the sidebar. Without a label only its icon is shown. */
class NavigationButton(
    x: Int,
    y: Int,
    width: Int,
    label: Component,
    private val icon: Icon,
    private val showLabel: Boolean,
    private val isSelected: () -> Boolean = { false },
    onClick: () -> Unit,
) : VersionedButton(x, y, width, HEIGHT, label, onClick) {

    init {
        if (!showLabel) setTooltip(Tooltip.create(label))
    }

    override fun draw(graphics: GuiGraphicsExtractor) {
        val selected = isSelected()
        val color = if (selected) Theme.ACCENT else if (isHovered || isFocused) Theme.TEXT else Theme.TEXT_MUTED
        if (selected) {
            graphics.fillRounded(x, y, width, height, Theme.ACCENT_DARK)
            graphics.fill(x, y + 4, x + 2, y + height - 4, Theme.ACCENT)
        } else if (isHovered || isFocused) {
            graphics.fillRounded(x, y, width, height, Theme.CARD)
        }
        icon.draw(graphics, if (showLabel) x + 4 else x + (width - Icon.SIZE) / 2, y + (height - Icon.SIZE) / 2, color)
        if (showLabel) {
            val font = Minecraft.getInstance().font
            graphics.text(font, font.shorten(message.string, width - 26), x + 23, y + (height - 8) / 2, color, false)
        }
    }

    companion object {
        const val HEIGHT = 20
    }
}

/** A switch with a knob that is on the right while it is switched on. */
class ToggleButton(x: Int, y: Int, label: Component, private val isOn: () -> Boolean, onClick: () -> Unit) :
    VersionedButton(x, y, WIDTH, HEIGHT, label, onClick) {

    override fun draw(graphics: GuiGraphicsExtractor) {
        val on = isOn()
        val pointed = isHovered || isFocused
        val track = if (on) (if (pointed) Theme.ACCENT_HOVER else Theme.ACCENT) else (if (pointed) Theme.BUTTON_HOVER else Theme.BUTTON)
        graphics.fillRounded(x, y, width, height, track)
        val knobX = if (on) x + width - KNOB - 2 else x + 2
        graphics.fillRounded(knobX, y + 2, KNOB, KNOB, if (on) Theme.ON_ACCENT else Theme.TEXT_MUTED)
    }

    companion object {
        const val WIDTH = 22
        const val HEIGHT = 12
        private const val KNOB = 8
    }
}

/** A small filled square to pick a colour. */
class ColorButton(x: Int, y: Int, size: Int, private val color: Int, private val isOn: () -> Boolean, onClick: () -> Unit) :
    VersionedButton(x, y, size, size, Component.literal("#%06X".format(color)), onClick) {

    override fun draw(graphics: GuiGraphicsExtractor) {
        if (isOn() || isHovered || isFocused) graphics.fillRounded(x, y, width, height, Theme.TEXT)
        graphics.fillRounded(x + 2, y + 2, width - 4, height - 4, Theme.opaque(color))
    }
}

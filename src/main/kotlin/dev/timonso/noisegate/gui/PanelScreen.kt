package dev.timonso.noisegate.gui

import dev.timonso.noisegate.compat.VersionedButton
import dev.timonso.noisegate.compat.VersionedScreen
import dev.timonso.noisegate.core.HexColor
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** Base for the screens of the mod: a centred panel and helpers to fill it. */
abstract class PanelScreen(title: Component, protected val parent: Screen?) : VersionedScreen(title) {
    private val drawings = mutableListOf<(GuiGraphicsExtractor) -> Unit>()

    // Three quarters of the screen, but never so small that the content would not fit.
    protected val panelWidth: Int get() = maxOf(width * 3 / 4, 460).coerceAtMost(width - 12)
    private val panelHeight: Int get() = maxOf(height * 4 / 5, 300).coerceAtMost(height - 12)
    protected val panelLeft: Int get() = (width - panelWidth) / 2

    protected val left: Int get() = panelLeft + PADDING
    protected val right: Int get() = panelLeft + panelWidth - PADDING
    protected val contentWidth: Int get() = right - left
    protected val top: Int get() = (height - panelHeight) / 2
    protected val bottom: Int get() = top + panelHeight

    /** Adds all widgets. Called again whenever the size or the content changes. */
    protected abstract fun build()

    final override fun init() {
        drawings.clear()
        build()
    }

    /** The strip at the top of the panel, with the title if one is given. */
    protected fun drawHeader(title: String? = null) {
        draw {
            it.fill(panelLeft + 1, top + 1, panelLeft + panelWidth - 1, top + HEADER_HEIGHT, Theme.HEADER)
            it.fill(panelLeft + 1, top + HEADER_HEIGHT, panelLeft + panelWidth - 1, top + HEADER_HEIGHT + 1, Theme.BORDER)
        }
        if (title != null) drawText(title, left, top + 8, Theme.GOLD)
    }

    /** Adds something that is drawn in every frame, below the widgets. */
    protected fun draw(drawing: (GuiGraphicsExtractor) -> Unit) {
        drawings += drawing
    }

    protected fun drawText(text: String, x: Int, y: Int, color: Int = Theme.TEXT, maxWidth: Int = contentWidth) {
        val fitting = font.shorten(text, maxWidth)
        draw { it.text(font, fitting, x, y, color, false) }
    }

    /** An icon on a coloured tile of 20 pixels. */
    protected fun drawTile(icon: Icon, x: Int, y: Int, color: () -> Int) = draw {
        it.fillBox(x, y, 20, 20, Theme.faint(color()))
        icon.draw(it, x + 2, y + 2, color())
    }

    /**
     * Some colours to click on and a field for any other one, aligned to [rightEdge].
     * Shows as many colours as fit between [leftEdge] and the field.
     */
    protected fun addColorPicker(
        y: Int, height: Int, leftEdge: Int, rightEdge: Int, label: Component, current: () -> Int, onPick: (Int) -> Unit,
    ) {
        val fieldLeft = rightEdge - COLOR_FIELD_WIDTH
        val step = height + 1
        val colors = Theme.TEXT_COLORS.take(((fieldLeft - 4 - leftEdge) / step).coerceAtLeast(0))
        colors.forEachIndexed { index, color ->
            val x = fieldLeft - 4 - (colors.size - index) * step
            add(
                ColorButton(x, y, height, color, { current() == color }) {
                    onPick(color)
                    rebuildWidgets()
                },
            )
        }
        addInput(fieldLeft, y, COLOR_FIELD_WIDTH, height, label, HexColor.format(current())) {
            // Without rebuilding the widgets, otherwise the field would lose the focus while typing.
            val color = HexColor.parse(it)
            if (color != null && color != current()) onPick(color)
        }
    }

    /** The width [addColorPicker] needs to show all colours. */
    protected fun colorPickerWidth(height: Int): Int = Theme.TEXT_COLORS.size * (height + 1) + 4 + COLOR_FIELD_WIDTH

    protected fun <T : VersionedButton> add(button: T): T = addRenderableWidget(button)

    protected fun addInput(
        x: Int, y: Int, width: Int, height: Int, label: Component, value: String, hint: Component? = null,
        onChange: (String) -> Unit,
    ): EditBox {
        val box = EditBox(font, x + 5, y + (height - 8) / 2, width - 10, 10, label)
        box.setBordered(false)
        box.setMaxLength(512)
        box.setValue(value)
        if (hint != null) box.setHint(hint)
        box.setResponder(onChange)
        draw { it.fillFramed(x, y, width, height, Theme.FIELD, if (box.isFocused) Theme.TEXT else Theme.BORDER_LIGHT) }
        return addRenderableWidget(box)
    }

    override fun drawBelowWidgets(graphics: GuiGraphicsExtractor) {
        graphics.fillFramed(panelLeft, top, panelWidth, bottom - top, Theme.PANEL, Theme.BORDER)
        drawings.forEach { it(graphics) }
    }

    override fun drawAboveWidgets(graphics: GuiGraphicsExtractor) = CopyNotice.draw(graphics, width)

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    protected companion object {
        const val PADDING = 10
        const val HEADER_HEIGHT = 24
        const val COLOR_FIELD_WIDTH = 58
    }
}

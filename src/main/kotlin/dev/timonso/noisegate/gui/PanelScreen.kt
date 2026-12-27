package dev.timonso.noisegate.gui

import dev.timonso.noisegate.compat.VersionedButton
import dev.timonso.noisegate.compat.VersionedScreen
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** Base for the screens of the mod: a centred panel, an optional sidebar and helpers to fill them. */
abstract class PanelScreen(title: Component, protected val parent: Screen?) : VersionedScreen(title) {
    private val drawings = mutableListOf<(GuiGraphicsExtractor) -> Unit>()

    // Three quarters of the screen, but never so small that the content would not fit.
    protected val panelWidth: Int get() = maxOf(width * 3 / 4, 460).coerceAtMost(width - 12)
    private val panelHeight: Int get() = maxOf(height * 4 / 5, 300).coerceAtMost(height - 12)
    protected val panelLeft: Int get() = (width - panelWidth) / 2
    protected open val sidebarWidth: Int get() = 0

    protected val left: Int get() = panelLeft + sidebarWidth + PADDING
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

    /** Adds something that is drawn in every frame, below the widgets. */
    protected fun draw(drawing: (GuiGraphicsExtractor) -> Unit) {
        drawings += drawing
    }

    protected fun drawText(text: String, x: Int, y: Int, color: Int = Theme.TEXT, maxWidth: Int = contentWidth) {
        val fitting = font.shorten(text, maxWidth)
        draw { it.text(font, fitting, x, y, color, false) }
    }

    /** An icon on a coloured tile of 20 pixels. */
    protected fun drawTile(icon: Icon, x: Int, y: Int, color: Int) = draw {
        it.fillRounded(x, y, 20, 20, Theme.faint(color))
        icon.draw(it, x + 2, y + 2, color)
    }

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
        draw { it.fillFramed(x, y, width, height, Theme.FIELD, if (box.isFocused) Theme.ACCENT else Theme.BORDER) }
        return addRenderableWidget(box)
    }

    override fun drawBelowWidgets(graphics: GuiGraphicsExtractor) {
        graphics.fillFramed(panelLeft, top, panelWidth, bottom - top, Theme.PANEL, Theme.BORDER)
        if (sidebarWidth > 0) {
            graphics.fill(panelLeft + 1, top + 1, panelLeft + sidebarWidth, bottom - 1, Theme.SIDEBAR)
        }
        drawings.forEach { it(graphics) }
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    protected companion object {
        const val PADDING = 10
    }
}

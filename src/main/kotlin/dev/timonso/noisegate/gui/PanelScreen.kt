package dev.timonso.noisegate.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** Base for the screens of the mod: a centred panel with a title and helpers to fill it. */
abstract class PanelScreen(title: Component, protected val parent: Screen?) : Screen(title) {
    private val texts = mutableListOf<(GuiGraphicsExtractor) -> Unit>()

    protected val panelWidth: Int get() = (width - 16).coerceAtMost(400)
    protected val left: Int get() = (width - panelWidth) / 2 + PADDING
    protected val right: Int get() = left + contentWidth
    protected val contentWidth: Int get() = panelWidth - 2 * PADDING
    protected val top: Int get() = 6
    protected val bottom: Int get() = height - 6

    /** Adds all widgets. Called again whenever the size or the content changes. */
    protected abstract fun build()

    final override fun init() {
        texts.clear()
        build()
    }

    protected fun drawText(text: String, x: Int, y: Int, color: Int = Theme.TEXT, maxWidth: Int = contentWidth) {
        val fitting = if (font.width(text) <= maxWidth) text else font.plainSubstrByWidth(text, maxWidth - 6) + "…"
        texts += { it.text(font, fitting, x, y, color, false) }
    }

    protected fun drawBox(x: Int, y: Int, width: Int, height: Int, color: Int) {
        texts += { it.fill(x, y, x + width, y + height, color) }
    }

    protected fun <T : FlatButton> add(button: T): T = addRenderableWidget(button)

    protected fun addInput(
        x: Int, y: Int, width: Int, label: Component, value: String, hint: Component? = null, onChange: (String) -> Unit,
    ): EditBox {
        val box = EditBox(font, x, y, width, 16, label)
        box.setMaxLength(512)
        box.setValue(value)
        if (hint != null) box.setHint(hint)
        box.setResponder(onChange)
        return addRenderableWidget(box)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        val x = (width - panelWidth) / 2
        graphics.fill(x, top, x + panelWidth, bottom, Theme.PANEL_BORDER)
        graphics.fill(x + 1, top + 1, x + panelWidth - 1, bottom - 1, Theme.PANEL)
        graphics.fill(x, top, x + panelWidth, top + 2, Theme.ACCENT)
        graphics.text(font, title, left, top + 9, Theme.TEXT, false)
        texts.forEach { it(graphics) }
        super.extractRenderState(graphics, mouseX, mouseY, a)
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    protected companion object {
        const val PADDING = 8
    }
}

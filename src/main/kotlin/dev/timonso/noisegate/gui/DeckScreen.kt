package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.DeckActions
import dev.timonso.noisegate.chat.DeckHotkeys
import dev.timonso.noisegate.compat.VersionedScreen
import dev.timonso.noisegate.core.DeckButton
import dev.timonso.noisegate.core.DeckLayout
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent

/** The deck with a mouse cursor, while the game stays visible behind it. */
class DeckScreen(private val openKey: KeyMapping? = null) : VersionedScreen(text("page.deck")) {

    private val deck get() = Noisegate.config.deck
    private lateinit var layout: DeckLayout

    /** Where the deck was grabbed to move it, measured from its top left corner. */
    private var grabbed: Pair<Int, Int>? = null

    override val blursGame: Boolean get() = false

    override fun isPauseScreen(): Boolean = false

    override fun init() {
        layout = DeckLayout(deck, width, height)
        deck.buttons.forEachIndexed { index, button ->
            val number = if (index < NUMBERS) index + 1 else null
            addRenderableWidget(DeckKey(layout.key(index), button, number) { press(button) })
        }
        val area = layout.area
        addHeaderButton(area.right - 31, Icon.LOCK, "deck.keep_open", isOn = { deck.keepOpen }) {
            deck.keepOpen = !deck.keepOpen
            Noisegate.save()
        }
        addHeaderButton(area.right - 16, Icon.OPTIONS, "deck.settings") {
            minecraft.gui.setScreen(NoisegateScreen(null, NoisegateScreen.Page.DECK))
        }
    }

    private fun addHeaderButton(x: Int, icon: Icon, key: String, isOn: () -> Boolean = { false }, onClick: () -> Unit) {
        val button = FlatButton(
            x, layout.area.y + 2, 14, 14, text(key), icon, ButtonStyle.QUIET,
            isOn = isOn, color = Theme.TEXT_MUTED, showLabel = false, onClick = onClick,
        )
        addRenderableWidget(button.withTooltip(text(key)))
    }

    private fun press(button: DeckButton) = DeckActions.press(button) { if (!deck.keepOpen) onClose() }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (openKey?.matches(event) == true) {
            onClose()
            return true
        }
        // An own key of a button wins over the numbers.
        val number = event.key() - InputConstants.KEY_1
        val button = DeckHotkeys.buttonFor(event) ?: if (number < NUMBERS) deck.buttons.getOrNull(number) else null
        if (button != null) {
            press(button)
            return true
        }
        return super.keyPressed(event)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true
        val area = layout.area
        if (!area.contains(event.x(), event.y()) || event.y() >= area.y + DeckLayout.HEADER) return false
        grabbed = (event.x().toInt() - area.x) to (event.y().toInt() - area.y)
        return true
    }

    override fun mouseDragged(event: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean {
        val offset = grabbed ?: return super.mouseDragged(event, deltaX, deltaY)
        layout.moveTo(deck, event.x().toInt() - offset.first, event.y().toInt() - offset.second)
        rebuildWidgets()
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        if (grabbed == null) return super.mouseReleased(event)
        grabbed = null
        Noisegate.save()
        return true
    }

    override fun drawBelowWidgets(graphics: GuiGraphicsExtractor) {
        DeckView.drawPanel(graphics, layout.area, title.string)
        if (deck.buttons.isEmpty()) {
            val key = layout.key(0)
            val message = font.shorten(text("deck.empty").string, layout.area.width - 8)
            graphics.text(font, message, layout.area.x + 4, key.y + (key.height - 8) / 2, Theme.TEXT_MUTED, false)
        }
    }

    private companion object {
        const val NUMBERS = 9
    }
}

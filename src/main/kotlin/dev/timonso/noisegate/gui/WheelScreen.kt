package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.DeckActions
import dev.timonso.noisegate.chat.DeckHotkeys
import dev.timonso.noisegate.compat.VersionedScreen
import dev.timonso.noisegate.core.DeckButton
import dev.timonso.noisegate.core.Wheel
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent

/**
 * The deck as a wheel. Either it is open while the key is held and letting go sends what the mouse points at,
 * or a tap of the key opens it, a click sends and another tap closes it.
 */
class WheelScreen(private val openKey: KeyMapping) : VersionedScreen(text("page.deck")) {

    private val deck get() = Noisegate.config.deck
    private lateinit var wheel: WheelView
    private var page = 0

    // Asked from the mouse itself, because the screen is only told about moves and may miss the first one.
    private val mouseX: Double get() = minecraft.mouseHandler.getScaledXPos(minecraft.window)
    private val mouseY: Double get() = minecraft.mouseHandler.getScaledYPos(minecraft.window)

    /** True while the key that opened the wheel is still down, so that its repeats do not close it. */
    private var held = isDown()

    override val blursGame: Boolean get() = false

    override fun isPauseScreen(): Boolean = false

    private fun isDown(): Boolean {
        val key = KeyMappingHelper.getBoundKeyOf(openKey)
        return key.type == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(key.value)
    }

    override fun init() {
        wheel = WheelView(width / 2, height / 2, ((minOf(width, height) - 20) / 2).coerceAtMost(MAX_RADIUS))
    }

    private fun shown(): List<DeckButton> = deck.buttons.drop(page * Wheel.SLOTS).take(Wheel.SLOTS)

    private fun buttonAt(x: Double, y: Double): DeckButton? = wheel.slotAt(x, y)?.let(shown()::getOrNull)

    private fun pointed(): DeckButton? = buttonAt(mouseX, mouseY)

    override fun drawBelowWidgets(graphics: GuiGraphicsExtractor) {
        val pages = Wheel.pages(deck.buttons.size)
        val footer = when {
            deck.buttons.isEmpty() -> text("deck.empty").string
            pages > 1 -> "${page + 1}/$pages"
            else -> ""
        }
        wheel.draw(graphics, shown(), wheel.slotAt(mouseX, mouseY), footer)
    }

    /** Closes the wheel before sending, because a command may open a screen of its own. */
    private fun choose(button: DeckButton?) {
        onClose()
        if (button != null) DeckActions.press(button)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (openKey.matches(event)) {
            if (!held) onClose()
            return true
        }
        val number = event.key() - InputConstants.KEY_1
        val button = DeckHotkeys.buttonFor(event) ?: if (number in 0 until Wheel.SLOTS) shown().getOrNull(number) else null
        if (button != null) {
            choose(button)
            return true
        }
        return super.keyPressed(event)
    }

    override fun keyReleased(event: KeyEvent): Boolean {
        if (!openKey.matches(event)) return super.keyReleased(event)
        held = false
        // Letting go in the middle closes the wheel without sending anything.
        if (!deck.wheelToggle) choose(pointed())
        return true
    }

    /** The key may have been let go before the wheel was there to be told about it. */
    override fun tick() {
        super.tick()
        if (held && !isDown()) {
            held = false
            if (!deck.wheelToggle) choose(pointed())
        }
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (openKey.matchesMouse(event)) {
            onClose()
            return true
        }
        // A click in the middle closes the wheel without sending anything.
        choose(if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) buttonAt(event.x(), event.y()) else null)
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        // The key that opens the wheel may be a button of the mouse.
        if (!openKey.matchesMouse(event)) return super.mouseReleased(event)
        if (!deck.wheelToggle) choose(pointed())
        return true
    }

    override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        val pages = Wheel.pages(deck.buttons.size)
        page = Math.floorMod(page - scrollY.toInt(), pages)
        return true
    }

    private companion object {
        const val MAX_RADIUS = 92
    }
}

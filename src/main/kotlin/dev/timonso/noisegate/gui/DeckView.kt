package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.DeckActions
import dev.timonso.noisegate.chat.DeckHotkeys
import dev.timonso.noisegate.compat.VersionedButton
import dev.timonso.noisegate.core.Area
import dev.timonso.noisegate.core.DeckButton
import dev.timonso.noisegate.core.DeckLayout
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ComponentPath
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.navigation.FocusNavigationEvent
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack

/** Draws the deck, on the screen while playing as well as in the screens. */
object DeckView {
    /** Draws an item with 16 pixels, or the icon of the deck where the game cannot show it. */
    fun drawIcon(graphics: GuiGraphicsExtractor, id: String, x: Int, y: Int, color: Int) {
        val stack = stackOf(id)
        if (stack == null) Icon.DECK.draw(graphics, x, y, color) else graphics.fakeItem(stack, x, y)
    }

    /** Null for an unknown item and before the first world, because items are not ready until then. */
    fun stackOf(id: String): ItemStack? {
        val item = Identifier.tryParse(id)?.let { BuiltInRegistries.ITEM.get(it).orElse(null) } ?: return null
        return if (item.areComponentsBound()) ItemStack(item) else null
    }

    fun drawPanel(graphics: GuiGraphicsExtractor, area: Area, title: String) {
        graphics.fillFramed(area.x, area.y, area.width, area.height, Theme.PANEL, Theme.BORDER)
        val font = Minecraft.getInstance().font
        graphics.text(font, font.shorten(title, area.width - 40), area.x + 5, area.y + 5, Theme.GOLD, false)
    }

    /** One button. [number] is the key of the keyboard that presses it, if there is one. */
    fun drawKey(graphics: GuiGraphicsExtractor, area: Area, button: DeckButton, pointed: Boolean, number: Int? = null) {
        val color = Theme.opaque(button.color)
        val fill = if (pointed) Theme.CARD_HOVER else Theme.CARD
        graphics.fillFramed(area.x, area.y, area.width, area.height, fill, if (pointed) Theme.TEXT else Theme.BORDER)
        graphics.fill(area.x + 1, area.bottom - 3, area.right - 1, area.bottom - 1, color)
        drawIcon(graphics, button.icon, area.x + (area.width - Icon.SIZE) / 2, area.y + 3, color)

        val font = Minecraft.getInstance().font
        val label = font.shorten(button.label, area.width - 4)
        graphics.text(font, label, area.x + (area.width - font.width(label)) / 2, area.y + 22, Theme.TEXT, false)
        if (number != null) graphics.text(font, "$number", area.x + 3, area.y + 3, Theme.TEXT_MUTED, false)
        val key = shortKeyName(button.key)
        if (key.isNotEmpty() && font.width(key) <= KEY_NAME_WIDTH) {
            graphics.text(font, key, area.right - 2 - font.width(key), area.y + 3, Theme.GOLD, false)
        }

        // Shows how long it takes until the next message can be sent.
        val waiting = DeckActions.remaining()
        if (waiting > 0f) {
            val covered = ((area.height - 2) * waiting).toInt()
            graphics.fill(area.x + 1, area.bottom - 1 - covered, area.right - 1, area.bottom - 1, WAITING)
        }
    }

    /** Short enough for the corner of a button, such as "N1" for the first key of the number pad. */
    private fun shortKeyName(key: String): String = when {
        key.isEmpty() -> ""
        key.startsWith(NUMPAD) && key.length == NUMPAD.length + 1 -> "N" + key.last()
        else -> DeckHotkeys.nameOf(key)
    }

    /** The deck as it stays on the screen while playing. */
    fun drawOnScreen(graphics: GuiGraphicsExtractor, hint: String) {
        val client = Minecraft.getInstance()
        val deck = Noisegate.config.deck
        if (!isOnScreen() || client.gui.hud.isHidden || client.gui.screen() is DeckScreen) return

        val layout = DeckLayout(deck, graphics.guiWidth(), graphics.guiHeight())
        drawPanel(graphics, layout.area, "Deck")
        graphics.text(client.font, hint, layout.area.right - client.font.width(hint) - 5, layout.area.y + 5, Theme.TEXT_MUTED, false)
        deck.buttons.forEachIndexed { index, button -> drawKey(graphics, layout.key(index), button, pointed = false) }
    }

    fun isOnScreen(): Boolean = Noisegate.config.deck.run { enabled && onScreen && buttons.isNotEmpty() }

    private const val WAITING = 0x90000000.toInt()
    private const val KEY_NAME_WIDTH = 11
    private const val NUMPAD = "key.keyboard.keypad."
}

/** A button of the deck that can be clicked. */
class DeckKey(private val area: Area, private val button: DeckButton, private val number: Int? = null, onClick: () -> Unit) :
    VersionedButton(area.x, area.y, area.width, area.height, Component.literal(button.label), onClick) {

    init {
        setTooltip(Tooltip.create(Component.literal(if (button.name.isBlank()) button.message else "${button.name}\n${button.message}")))
    }

    override fun draw(graphics: GuiGraphicsExtractor) =
        DeckView.drawKey(graphics, area, button, isHovered || isFocused, number)

    /** The arrow keys must not move away from the input field of the chat. */
    override fun nextFocusPath(event: FocusNavigationEvent): ComponentPath? =
        if (Minecraft.getInstance().gui.screen() is DeckScreen) super.nextFocusPath(event) else null
}

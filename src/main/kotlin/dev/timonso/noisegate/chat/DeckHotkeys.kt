package dev.timonso.noisegate.chat

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.core.DeckButton
import net.minecraft.client.Minecraft
import net.minecraft.client.input.KeyEvent

/** The keys that can be given to single buttons of the deck. */
object DeckHotkeys {
    /** Only while playing: whatever is typed into the chat or another screen must not send anything. */
    @JvmStatic
    fun pressed(event: KeyEvent) {
        val client = Minecraft.getInstance()
        if (client.gui.screen() != null || client.gui.overlay() != null) return
        DeckActions.press(buttonFor(event) ?: return)
    }

    fun buttonFor(event: KeyEvent): DeckButton? {
        val deck = Noisegate.config.deck
        return if (deck.enabled) deck.buttonFor(InputConstants.getKey(event).name) else null
    }

    /** The name of a key as the controls of the game show it. */
    fun nameOf(key: String): String = runCatching { InputConstants.getKey(key).displayName.string }.getOrDefault(key)
}

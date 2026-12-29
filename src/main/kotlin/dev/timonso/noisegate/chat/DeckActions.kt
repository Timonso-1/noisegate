package dev.timonso.noisegate.chat

import dev.timonso.noisegate.core.Cooldown
import dev.timonso.noisegate.core.DeckButton
import net.minecraft.client.Minecraft

/** Sends what belongs to a button of the deck. */
object DeckActions {
    private val cooldown = Cooldown(1000)

    fun remaining(): Float = cooldown.remaining(System.currentTimeMillis())

    /**
     * Sends the message of [button], after [beforeSending]. Does nothing without a server, without a message
     * or too soon after the last one.
     */
    fun press(button: DeckButton, beforeSending: () -> Unit = {}) {
        val connection = Minecraft.getInstance().connection ?: return
        val outgoing = button.outgoing() ?: return
        if (!cooldown.tryUse(System.currentTimeMillis())) return
        beforeSending()
        if (outgoing.isCommand) connection.sendCommand(outgoing.text) else connection.sendChat(outgoing.text)
    }
}

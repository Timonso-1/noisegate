package dev.timonso.noisegate.chat

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.chat.GuiMessage

/** Extra access to Minecraft's chat, added to it by ChatComponentMixin. */
interface FilterableChat {
    /** All stored messages, newest first. */
    fun noisegateMessages(): MutableList<GuiMessage>

    /** Rebuilds the visible lines from the stored messages. */
    fun noisegateRefresh()

    companion object {
        fun current(): FilterableChat = Minecraft.getInstance().gui.hud.chat as FilterableChat
    }
}

package dev.timonso.noisegate.chat

import com.google.common.collect.MapMaker
import net.minecraft.network.chat.Component

/** What the mod knows about a message in the chat. [text] is the text before any changes. */
data class MessageInfo(val text: String, val fromPlayer: Boolean, val highlighted: Boolean) {

    companion object {
        /** Compares keys by identity and forgets messages that the chat no longer holds. */
        private val known = MapMaker().weakKeys().makeMap<Component, MessageInfo>()

        fun remember(content: Component, info: MessageInfo) {
            known[content] = info
        }

        /** Messages that were added before the mod saw them count as system messages. */
        fun of(content: Component): MessageInfo =
            known[content] ?: MessageInfo(ComponentEditor.textOf(content), fromPlayer = false, highlighted = false)
    }
}

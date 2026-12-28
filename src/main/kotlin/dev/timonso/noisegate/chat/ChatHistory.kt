package dev.timonso.noisegate.chat

import net.minecraft.client.multiplayer.chat.GuiMessageTag
import net.minecraft.network.chat.Component

/** A message as it is shown, together with the moment it arrived. */
class ShownMessage(
    val content: Component,
    val info: MessageInfo,
    val tag: GuiMessageTag?,
    private val arrived: Long = System.currentTimeMillis(),
) {
    /** Milliseconds since the message arrived. */
    val age: Long get() = System.currentTimeMillis() - arrived
}

/** The latest messages, oldest first. Fills new chat windows and the preview in the editor. */
object ChatHistory {
    private const val MAX_MESSAGES = 500
    private val stored = ArrayDeque<ShownMessage>()

    val messages: List<ShownMessage> get() = stored

    fun add(message: ShownMessage) {
        stored.addLast(message)
        if (stored.size > MAX_MESSAGES) stored.removeFirst()
    }

    /** Forgets the latest message with this text, because a merged one takes its place. */
    fun removeLatest(text: String) {
        val index = stored.indexOfLast { it.info.text == text }
        if (index >= 0) stored.removeAt(index)
    }

    fun removeIf(matches: (ShownMessage) -> Boolean) {
        stored.removeAll(matches)
    }

    fun clear() = stored.clear()
}

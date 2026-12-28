package dev.timonso.noisegate.chat

import dev.timonso.noisegate.Noisegate
import net.minecraft.client.multiplayer.chat.GuiMessageTag
import net.minecraft.network.chat.Component
import java.time.Duration
import java.time.LocalTime

/** A message as it is shown, together with the moment it arrived. */
class ShownMessage(
    val content: Component,
    val info: MessageInfo,
    val tag: GuiMessageTag?,
    private val arrived: Long = System.currentTimeMillis(),
) {
    /** Milliseconds since the message arrived. */
    val age: Long get() = System.currentTimeMillis() - arrived

    /** The time of day at which the message arrived. */
    val time: LocalTime get() = LocalTime.now().minus(Duration.ofMillis(age))
}

/** The latest messages, oldest first. Fills new chat windows and the preview in the editor. */
object ChatHistory {
    private const val MAX_MESSAGES = 500
    private const val LONG_HISTORY = 16_384
    private val stored = ArrayDeque<ShownMessage>()

    val messages: List<ShownMessage> get() = stored

    /** How much is kept instead of [usual]. Minecraft's own limits are raised through the mixin as well. */
    @JvmStatic
    fun lineLimit(usual: Int): Int =
        if (Noisegate.config.enabled && Noisegate.config.longHistory) LONG_HISTORY else usual

    fun add(message: ShownMessage) {
        stored.addLast(message)
        while (stored.size > lineLimit(MAX_MESSAGES)) stored.removeFirst()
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

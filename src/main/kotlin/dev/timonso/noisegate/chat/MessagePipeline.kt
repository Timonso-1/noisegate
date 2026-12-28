package dev.timonso.noisegate.chat

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.compat.Versioned
import dev.timonso.noisegate.core.OwnActivity
import dev.timonso.noisegate.core.RepeatDetector
import dev.timonso.noisegate.core.Timestamp
import dev.timonso.noisegate.core.Verdict
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.chat.GuiMessageTag
import net.minecraft.network.chat.Component
import java.time.LocalTime

/** The way of a message from arriving at the client to being added to the chat. */
object MessagePipeline {
    class Output(val content: Component, val tag: GuiMessageTag?)

    private val repeats = RepeatDetector()

    /** Called by ChatComponentMixin. Returns null if the message must not be shown. */
    @JvmStatic
    fun process(chat: FilterableChat, content: Component, fromPlayer: Boolean, tag: GuiMessageTag?): Output? {
        if (!Noisegate.config.enabled) return Output(content, tag)
        return try {
            filter(chat, content, fromPlayer, tag)
        } catch (exception: Exception) {
            // Showing a message unfiltered is better than losing it.
            Noisegate.LOGGER.error("Could not filter a chat message", exception)
            Output(content, tag)
        }
    }

    /** Called by ChatComponentMixin when the game empties the chat, for example after leaving a server. */
    @JvmStatic
    fun reset() {
        repeats.clear()
        ChatHistory.clear()
        ChatWindows.onHistoryChanged()
    }

    private fun filter(chat: FilterableChat, content: Component, fromPlayer: Boolean, tag: GuiMessageTag?): Output? {
        val text = ComponentEditor.textOf(content)
        val verdict = Noisegate.engine.evaluate(text, fromPlayer)

        if (verdict.sound) playSound()
        if (verdict.hidden || verdict.edits.any { it.replacement != null }) {
            FilterLog.add(FilterLog.Entry(LocalTime.now(), verdict.matchedRules, text, verdict.hidden))
        }
        val mentioned = OwnActivity.isMention(text, Noisegate.playerName)
        Noisegate.count { countMessage(verdict, mentioned) }
        if (verdict.hidden) return null

        val info = MessageInfo(text, fromPlayer, verdict.isHighlighted)
        val copies = mergeRepeats(chat, text)
        val shown = decorate(ComponentEditor.apply(content, verdict.edits), copies)
        val shownIn = ChatWindows.namesShowing(info) + ChatTabs.namesShowing(info)
        val inMainChat = !ChatWindows.claims(info)
        Noisegate.count { countShown(shownIn, inMainChat, repeated = copies > 1) }
        MessageInfo.remember(shown, info)
        val shownTag = highlightTag(verdict) ?: tag
        ChatHistory.add(ShownMessage(shown, info, shownTag))
        ChatWindows.onHistoryChanged()
        ChatTabs.countUnread(info)
        return Output(shown, shownTag)
    }

    /** Removes the previous copy of a repeated message. Returns how often it was sent so far. */
    private fun mergeRepeats(chat: FilterableChat, text: String): Int {
        // Blank lines and separators such as "-----" belong to the layout of server messages.
        if (!Noisegate.config.mergeRepeats || text.none { it.isLetterOrDigit() }) return 1

        val count = repeats.register(text, Noisegate.config.mergeWindowSeconds)
        if (count > 1) {
            ChatHistory.removeLatest(text)
            val messages = chat.noisegateMessages()
            val previous = messages.indexOfFirst { MessageInfo.of(it.content()).text == text }
            if (previous >= 0) {
                messages.removeAt(previous)
                chat.noisegateRefresh()
            }
        }
        return count
    }

    private fun decorate(content: Component, count: Int): Component {
        // Always a new component, because MessageInfo tells messages apart by identity.
        val result = Component.empty()
        val config = Noisegate.config
        if (config.timestamps) {
            val time = Timestamp.format(LocalTime.now(), config.timestampTwelveHours, config.timestampSeconds)
            result.append(Component.literal("[$time] ").withStyle { it.withColor(config.timestampColor) })
        }
        result.append(content)
        if (count > 1) result.append(Component.literal(" (x$count)").withStyle(ChatFormatting.GRAY))
        return result
    }

    private fun highlightTag(verdict: Verdict): GuiMessageTag? = verdict.highlightColor?.let { color ->
        GuiMessageTag(color, null, Noisegate.text("tag.highlight", verdict.matchedRules.joinToString()), "Noisegate")
    }

    private fun playSound() {
        Minecraft.getInstance().soundManager.play(Versioned.notificationSound())
    }
}

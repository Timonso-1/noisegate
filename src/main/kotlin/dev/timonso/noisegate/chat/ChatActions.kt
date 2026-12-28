package dev.timonso.noisegate.chat

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.MatchMode
import dev.timonso.noisegate.core.PatternSet
import dev.timonso.noisegate.core.RuleAction
import dev.timonso.noisegate.core.Sender
import net.minecraft.client.Minecraft

/** What can be done with a message in the chat. */
object ChatActions {
    /** The text of the message under the mouse, as it arrived. */
    fun textAt(x: Double, y: Double): String? {
        if (!Noisegate.config.enabled) return null
        ChatWindows.messageAt(x, y)?.let { return it.info.text }
        if (ChatWindows.replacesMainChat()) return null
        return FilterableChat.current().noisegateMessageAt(x, y)?.let { MessageInfo.of(it.content()).text }
    }

    /** The other players of the server who are named as the sender of the message. */
    fun sendersOf(text: String): List<String> {
        val online = Minecraft.getInstance().connection?.onlinePlayers?.map { it.profile.name() }.orEmpty()
        return Sender.namedIn(text, online.filter { !it.equals(Noisegate.playerName, ignoreCase = true) })
    }

    /** Adds a rule for the messages of this player and takes the ones that are already there out of the chat. */
    fun hidePlayer(name: String) {
        val rule = FilterRule(
            name = Noisegate.text("menu.rule_name", name).string,
            pattern = Sender.patternFor(name),
            mode = MatchMode.REGEX,
            action = RuleAction.HIDE,
        )
        Noisegate.config.rules.add(rule)
        Noisegate.saveAndApply()

        val matcher = PatternSet(rule.patterns, rule.mode)
        ChatHistory.removeIf { matcher.matches(it.info.text) }
        val chat = FilterableChat.current()
        chat.noisegateMessages().removeAll { matcher.matches(MessageInfo.of(it.content()).text) }
        chat.noisegateRefresh()
    }
}

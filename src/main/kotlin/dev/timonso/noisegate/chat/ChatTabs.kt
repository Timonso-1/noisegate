package dev.timonso.noisegate.chat

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.PatternMatcher
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

/** Decides which messages the selected tab shows and counts the unread ones in the others. */
object ChatTabs {
    class View(val tab: ChatTab, private val matcher: PatternMatcher?) {
        var unread = 0

        fun shows(info: MessageInfo): Boolean {
            if (!tab.scope.includes(info.fromPlayer)) return false
            if (tab.onlyHighlighted && !info.highlighted) return false
            return tab.pattern.isBlank() || matcher?.matches(info.text) == true
        }
    }

    var views: List<View> = emptyList()
        private set
    var selected = 0
        private set

    private val isActive: Boolean
        get() = Noisegate.config.enabled && Noisegate.config.showTabs && views.isNotEmpty()

    fun rebuild(tabs: List<ChatTab>, playerName: String) {
        views = tabs.map { View(it, PatternMatcher.compile(it.pattern, it.mode, playerName = playerName)) }
        selected = selected.coerceIn(0, (views.size - 1).coerceAtLeast(0))
        refreshChat()
    }

    fun select(index: Int) {
        selected = index
        views[index].unread = 0
        refreshChat()
    }

    /** Called by ChatComponentMixin for every message that is about to become visible. */
    @JvmStatic
    fun shows(content: Component): Boolean = !isActive || views[selected].shows(MessageInfo.of(content))

    /** A message is unread in every tab that shows it unless the selected tab shows it as well. */
    fun countUnread(info: MessageInfo) {
        if (!isActive || views[selected].shows(info)) return
        views.filter { it.shows(info) }.forEach { it.unread++ }
    }

    fun reset() {
        views.forEach { it.unread = 0 }
        selected = 0
    }

    private fun refreshChat() {
        // The config is loaded before the game has created its interface.
        @Suppress("UNNECESSARY_SAFE_CALL")
        val chat = Minecraft.getInstance()?.gui?.hud?.chat ?: return
        chat.resetChatScroll()
        (chat as FilterableChat).noisegateRefresh()
    }
}

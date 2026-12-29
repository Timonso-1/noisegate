package dev.timonso.noisegate.chat

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.TabFilter
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

/**
 * Decides which messages the main chat shows and counts the unread ones of the other tabs.
 * The first tab always exists and shows everything that is not in a window.
 */
object ChatTabs {
    /** [label] stays a component, because the tabs are created before the game has loaded its translations. */
    class View(private val label: Component, tab: ChatTab, playerName: String) {
        /** Whether the main chat leaves the messages of this tab out. */
        val exclusive = tab.onlyInThisTab
        val color: Int = tab.color
        private val filter = TabFilter(tab, playerName)
        var unread = 0
        val name: String get() = label.string

        fun shows(info: MessageInfo): Boolean = filter.shows(info.text, info.fromPlayer, info.highlighted)
    }

    var views: List<View> = emptyList()
        private set
    var selected = 0
        private set

    private val isActive: Boolean
        get() = Noisegate.config.enabled && Noisegate.config.showTabs && views.isNotEmpty()

    /** The selected tab. */
    val current: View? get() = if (isActive) views.getOrNull(selected) else null

    fun rebuild(tabs: List<ChatTab>, playerName: String) {
        val shown = tabs.filter { it.enabled && it.window == null }
        val mainChat = View(Noisegate.text("main_chat.tab"), ChatTab(color = Noisegate.config.mainChatColor), playerName)
        views = listOf(mainChat) + shown.map { View(Component.literal(it.name), it, playerName) }
        selected = selected.coerceIn(0, (views.size - 1).coerceAtLeast(0))
        refreshChat()
    }

    /** Whether the main chat leaves out this message, because it has its place in another tab. */
    fun claims(info: MessageInfo): Boolean = isActive && views.drop(1).any { it.exclusive && it.shows(info) }

    /** Whether the tab at [index] lists this message. The first one is the main chat. */
    private fun lists(index: Int, info: MessageInfo): Boolean =
        views[index].shows(info) && (index != 0 || !claims(info))

    /** The names of the tabs this message appears in, without the main chat. */
    fun namesShowing(info: MessageInfo): List<String> =
        if (ChatWindows.claims(info)) emptyList() else views.drop(1).filter { it.shows(info) }.map { it.name }

    fun select(index: Int) {
        selected = index
        views[index].unread = 0
        refreshChat()
    }

    /** Called by ChatComponentMixin for every message that is about to become visible. */
    @JvmStatic
    fun shows(content: Component): Boolean {
        val info = MessageInfo.of(content)
        return !ChatWindows.claims(info) && (!isActive || lists(selected, info))
    }

    /** A message is unread in every tab that shows it unless the selected tab shows it as well. */
    fun countUnread(info: MessageInfo) {
        if (!isActive || ChatWindows.claims(info) || lists(selected, info)) return
        views.indices.filter { lists(it, info) }.forEach { views[it].unread++ }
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

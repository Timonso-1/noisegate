package dev.timonso.noisegate.core

/**
 * A filtered view of the chat. A tab without a pattern shows everything in its scope.
 * With a [window] it has its own place on the screen instead of a button in the tab bar.
 */
data class ChatTab(
    var name: String = "",
    var enabled: Boolean = true,
    var scope: MessageScope = MessageScope.ALL,
    var onlyHighlighted: Boolean = false,
    var pattern: String = "",
    var mode: MatchMode = MatchMode.CONTAINS,
    var window: WindowPlacement? = null,
    /** Only matters for windows: whether the normal chat shows the messages as well. */
    var alsoInMainChat: Boolean = false,
    /** Only matters for tabs: whether the main chat leaves the messages to this tab. Off, so old tabs keep their messages in both. */
    var onlyInThisTab: Boolean = false,
    var color: Int = FilterRule.DEFAULT_COLOR,
    /** Further patterns besides [pattern]. A message only has to match one of them. */
    var morePatterns: List<String> = emptyList(),
) {
    val patterns: List<String> get() = (listOf(pattern) + morePatterns).filter { it.isNotBlank() }

    fun replacePatterns(all: List<String>) {
        val filled = all.filter { it.isNotBlank() }
        pattern = filled.firstOrNull().orEmpty()
        morePatterns = filled.drop(1)
    }

    /** Whether the main chat shows the messages of this tab or window too. */
    var shownInMainChat: Boolean
        get() = if (window != null) alsoInMainChat else !onlyInThisTab
        set(value) {
            if (window != null) alsoInMainChat = value else onlyInThisTab = !value
        }

    /** A copy that shares nothing with the original, unlike [copy]. */
    fun duplicate(): ChatTab = copy(window = window?.copy())
}

/** Decides which messages belong to a [tab]. */
class TabFilter(val tab: ChatTab, playerName: String = "") {
    private val patterns = tab.patterns
    private val matchers = PatternSet(patterns, tab.mode, playerName = playerName)

    fun shows(text: String, fromPlayer: Boolean, highlighted: Boolean): Boolean {
        if (!tab.scope.includes(fromPlayer)) return false
        if (tab.onlyHighlighted && !highlighted) return false
        return matchesPattern(text)
    }

    /** Only looks at the pattern and ignores the other settings of the tab. */
    fun matchesPattern(text: String): Boolean = patterns.isEmpty() || matchers.matches(text)
}

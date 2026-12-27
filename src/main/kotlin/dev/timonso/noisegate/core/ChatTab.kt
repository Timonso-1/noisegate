package dev.timonso.noisegate.core

/** A filtered view of the chat. A tab without a pattern shows everything in its scope. */
data class ChatTab(
    var name: String = "",
    var scope: MessageScope = MessageScope.ALL,
    var onlyHighlighted: Boolean = false,
    var pattern: String = "",
    var mode: MatchMode = MatchMode.CONTAINS,
)

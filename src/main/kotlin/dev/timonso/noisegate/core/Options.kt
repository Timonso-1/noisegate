package dev.timonso.noisegate.core

/** How the pattern of a rule or tab is compared with a message. */
enum class MatchMode { CONTAINS, WORD, STARTS_WITH, EXACT, REGEX }

/** What happens to a message once a rule matches. */
enum class RuleAction {
    /** The message never reaches the chat, only the log. */
    HIDE,

    /** The matched part is replaced with asterisks. */
    CENSOR,

    /** The matched part is replaced with a custom text. */
    REPLACE,

    /** The matched part is coloured and the line gets a marker. */
    HIGHLIGHT,

    /** The message is shown as it is and later rules are skipped. */
    ALLOW,
}

/** Which kind of message a rule or tab applies to. */
enum class MessageScope {
    ALL,
    PLAYERS,
    SYSTEM;

    fun includes(fromPlayer: Boolean): Boolean = when (this) {
        ALL -> true
        PLAYERS -> fromPlayer
        SYSTEM -> !fromPlayer
    }
}

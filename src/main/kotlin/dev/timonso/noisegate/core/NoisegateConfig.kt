package dev.timonso.noisegate.core

data class NoisegateConfig(
    var enabled: Boolean = true,
    var showTabs: Boolean = true,
    var timestamps: Boolean = false,
    var timestampTwelveHours: Boolean = false,
    var timestampSeconds: Boolean = false,
    var timestampColor: Int = 0x555555,
    /** Keeps 16384 lines instead of the 100 of Minecraft. */
    var longHistory: Boolean = false,
    var mergeRepeats: Boolean = true,
    /** Repeats are only merged when they arrive within this many seconds. */
    var mergeWindowSeconds: Int = 60,
    var rules: MutableList<FilterRule> = defaultRules(),
    var tabs: MutableList<ChatTab> = defaultTabs(),
    /** Where the main chat is, or null for the place and size that Minecraft gives it. */
    var mainChat: WindowPlacement? = null,
    var mainChatColor: Int = 0x60A5FA,
    /** While false, windows can be moved and resized in the open chat. */
    var layoutLocked: Boolean = false,
    var deck: Deck = Deck(),
) {
    companion object {
        /** Examples to start from. They are disabled, so a fresh install changes nothing. */
        fun defaultRules(): MutableList<FilterRule> = mutableListOf(
            FilterRule(
                name = "Mentions",
                enabled = false,
                pattern = PatternMatcher.PLAYER_PLACEHOLDER,
                mode = MatchMode.WORD,
                action = RuleAction.HIGHLIGHT,
                sound = true,
            ),
            FilterRule(
                name = "Join / Leave",
                enabled = false,
                pattern = "(joined|left) the game|hat das Spiel (betreten|verlassen)",
                mode = MatchMode.REGEX,
                scope = MessageScope.SYSTEM,
            ),
            FilterRule(
                name = "Links",
                enabled = false,
                pattern = "(https?://|www\\.)\\S+|discord\\.gg/\\S+",
                mode = MatchMode.REGEX,
                action = RuleAction.CENSOR,
                scope = MessageScope.PLAYERS,
            ),
        )

        fun defaultTabs(): MutableList<ChatTab> = mutableListOf(
            ChatTab(name = "Players", scope = MessageScope.PLAYERS),
            ChatTab(name = "System", scope = MessageScope.SYSTEM),
            ChatTab(name = "Highlights", onlyHighlighted = true),
        )
    }
}

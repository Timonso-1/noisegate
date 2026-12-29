package dev.timonso.noisegate.config

import dev.timonso.noisegate.core.NoisegateConfig

/** Settings that belong together and can be taken from another profile. */
enum class SettingGroup {
    TIMESTAMPS, HISTORY, REPEATS, TAB_BAR, MAIN_CHAT, DECK;

    fun differs(first: NoisegateConfig, second: NoisegateConfig): Boolean = values(first) != values(second)

    fun copy(from: NoisegateConfig, to: NoisegateConfig) {
        when (this) {
            TIMESTAMPS -> {
                to.timestamps = from.timestamps
                to.timestampTwelveHours = from.timestampTwelveHours
                to.timestampSeconds = from.timestampSeconds
                to.timestampColor = from.timestampColor
            }
            HISTORY -> to.longHistory = from.longHistory
            REPEATS -> {
                to.mergeRepeats = from.mergeRepeats
                to.mergeWindowSeconds = from.mergeWindowSeconds
            }
            TAB_BAR -> to.showTabs = from.showTabs
            MAIN_CHAT -> {
                to.mainChat = from.mainChat?.copy()
                to.mainChatColor = from.mainChatColor
            }
            DECK -> to.deck = from.deck.duplicate()
        }
    }

    private fun values(config: NoisegateConfig): List<Any?> = when (this) {
        TIMESTAMPS -> listOf(
            config.timestamps,
            config.timestampTwelveHours,
            config.timestampSeconds,
            config.timestampColor,
        )
        HISTORY -> listOf(config.longHistory)
        REPEATS -> listOf(config.mergeRepeats, config.mergeWindowSeconds)
        TAB_BAR -> listOf(config.showTabs)
        MAIN_CHAT -> listOf(config.mainChat, config.mainChatColor)
        DECK -> listOf(config.deck)
    }
}

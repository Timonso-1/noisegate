package dev.timonso.noisegate.core

/**
 * One entry of the rule list. Every property has a default value,
 * so configs written by older versions can still be read.
 */
data class FilterRule(
    var name: String = "",
    var enabled: Boolean = true,
    var pattern: String = "",
    var mode: MatchMode = MatchMode.CONTAINS,
    var action: RuleAction = RuleAction.HIDE,
    var scope: MessageScope = MessageScope.ALL,
    var ignoreCase: Boolean = true,
    /** Also finds spellings such as "b4d" or "b a d". Has no effect on [MatchMode.REGEX]. */
    var catchEvasion: Boolean = false,
    var replacement: String = "",
    var color: Int = DEFAULT_COLOR,
    var sound: Boolean = false,
) {
    companion object {
        const val DEFAULT_COLOR = 0x2DD4BF
    }
}

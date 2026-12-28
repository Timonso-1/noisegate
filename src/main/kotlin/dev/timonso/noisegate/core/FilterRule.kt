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
    /** Further patterns besides [pattern]. A message only has to match one of them. */
    var morePatterns: List<String> = emptyList(),
) {
    val patterns: List<String> get() = (listOf(pattern) + morePatterns).filter { it.isNotBlank() }

    /** A rule without a name is called by its first pattern. */
    val label: String get() = name.ifBlank { patterns.firstOrNull().orEmpty() }

    fun replacePatterns(all: List<String>) {
        val filled = all.filter { it.isNotBlank() }
        pattern = filled.firstOrNull().orEmpty()
        morePatterns = filled.drop(1)
    }

    companion object {
        const val DEFAULT_COLOR = 0x2DD4BF
    }
}

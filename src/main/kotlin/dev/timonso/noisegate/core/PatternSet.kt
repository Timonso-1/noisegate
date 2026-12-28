package dev.timonso.noisegate.core

/** Several patterns that are searched for together. A text matches if any of them does. */
class PatternSet(
    patterns: List<String>,
    mode: MatchMode,
    ignoreCase: Boolean = true,
    catchEvasion: Boolean = false,
    playerName: String = "",
) {
    private val matchers = patterns.map { PatternMatcher.compile(it, mode, ignoreCase, catchEvasion, playerName) }

    /** Whether there is at least one pattern and each of them can be used. */
    val isValid: Boolean = matchers.isNotEmpty() && matchers.all { it != null }

    /** Invalid patterns are left out, the others still work. */
    private val usable = matchers.filterNotNull()

    val isEmpty: Boolean get() = usable.isEmpty()

    fun matches(text: String): Boolean = usable.any { it.matches(text) }

    /** All places in [text] that match, in order. Places that overlap become one. */
    fun find(text: String): List<IntRange> {
        val found = usable.flatMap { it.find(text) }.sortedBy { it.first }
        val joined = mutableListOf<IntRange>()
        for (range in found) {
            val previous = joined.lastOrNull()
            if (previous == null || range.first > previous.last) {
                joined += range
            } else {
                joined[joined.lastIndex] = previous.first..maxOf(previous.last, range.last)
            }
        }
        return joined
    }
}

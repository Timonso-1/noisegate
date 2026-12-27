package dev.timonso.noisegate.core

/** A pattern that is ready to be searched for. Create it with [compile]. */
class PatternMatcher private constructor(
    private val regex: Regex,
    private val normalize: Boolean,
) {
    /** All places in [text] that match, in the order in which they appear. */
    fun find(text: String): List<IntRange> {
        if (!normalize) return search(text)
        val normalized = NormalizedText.of(text)
        return search(normalized.text).map(normalized::toOriginal)
    }

    fun matches(text: String): Boolean = find(text).isNotEmpty()

    private fun search(text: String): List<IntRange> = try {
        regex.findAll(LimitedText(text))
            .map { it.range }
            .filterNot { it.isEmpty() }
            .toList()
    } catch (_: SearchTooExpensive) {
        emptyList()
    }

    companion object {
        /** Stands for the name of the player who uses the mod. */
        const val PLAYER_PLACEHOLDER = "{player}"

        private const val WORD_START = "(?<![\\p{L}\\p{N}_])"
        private const val WORD_END = "(?![\\p{L}\\p{N}_])"

        /** Returns null if [pattern] is blank or not a valid regular expression. */
        fun compile(
            pattern: String,
            mode: MatchMode,
            ignoreCase: Boolean = true,
            catchEvasion: Boolean = false,
            playerName: String = "",
        ): PatternMatcher? {
            if (pattern.isBlank()) return null
            if (PLAYER_PLACEHOLDER in pattern && playerName.isEmpty()) return null

            val normalize = catchEvasion && mode != MatchMode.REGEX
            val source = if (mode == MatchMode.REGEX) {
                pattern.replace(PLAYER_PLACEHOLDER, Regex.escape(playerName))
            } else {
                val plain = pattern.replace(PLAYER_PLACEHOLDER, playerName)
                val literal = Regex.escape(if (normalize) NormalizedText.of(plain).text else plain)
                when (mode) {
                    MatchMode.WORD -> WORD_START + literal + WORD_END
                    MatchMode.STARTS_WITH -> "\\A$literal"
                    MatchMode.EXACT -> "\\A$literal\\z"
                    else -> literal
                }
            }

            val options = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
            return try {
                PatternMatcher(Regex(source, options), normalize)
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
}

private class SearchTooExpensive : RuntimeException(null, null, false, false)

/**
 * Text that can only be read a limited number of times. Some regular expressions need
 * an enormous number of steps for certain messages and would freeze the game.
 */
private class LimitedText(
    private val text: CharSequence,
    private val budget: IntArray = intArrayOf(500_000),
) : CharSequence {
    override val length: Int get() = text.length

    override fun get(index: Int): Char {
        if (budget[0]-- <= 0) throw SearchTooExpensive()
        return text[index]
    }

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
        LimitedText(text.subSequence(startIndex, endIndex), budget)

    override fun toString(): String = text.toString()
}

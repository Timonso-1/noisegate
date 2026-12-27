package dev.timonso.noisegate.core

import java.text.Normalizer

/**
 * A simplified copy of a text in which common tricks to dodge a filter are undone:
 * "B.4.D" becomes "bad". [origin] remembers for each character where it came from,
 * so a match can be mapped back to the original text.
 */
class NormalizedText private constructor(val text: String, private val origin: IntArray) {

    fun toOriginal(range: IntRange): IntRange = origin[range.first]..origin[range.last]

    companion object {
        private val LOOKALIKES = mapOf(
            '0' to 'o', '1' to 'i', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't',
            '@' to 'a', '$' to 's', '!' to 'i', '|' to 'i',
        )

        fun of(source: String): NormalizedText {
            val chars = StringBuilder()
            val origin = ArrayList<Int>()

            source.forEachIndexed { index, char ->
                for (simple in simplify(source, index, char)) {
                    chars.append(simple)
                    origin.add(index)
                }
            }
            return joinSpacedLetters(chars.toString(), origin)
        }

        private fun simplify(source: String, index: Int, char: Char): String {
            val lookalike = LOOKALIKES[char]
            if (lookalike != null) {
                // "!" and "|" only count as letters inside a word, "hey!" stays "hey!".
                val isPunctuation = char in "!|" && source.getOrNull(index + 1)?.isLetterOrDigit() != true
                return if (isPunctuation) char.toString() else lookalike.toString()
            }
            if (char == 'ß') return "ss"
            if (char.code < 128) return char.lowercase()
            return Normalizer.normalize(char.toString(), Normalizer.Form.NFKD)
                .filter { it.category != CharCategory.NON_SPACING_MARK }
                .lowercase()
        }

        /** Drops separators between single letters: "b a d" becomes "bad", "a bad day" stays. */
        private fun joinSpacedLetters(text: String, origin: List<Int>): NormalizedText {
            fun isSingleLetter(index: Int): Boolean =
                text.getOrNull(index)?.isLetterOrDigit() == true &&
                    text.getOrNull(index - 1)?.isLetterOrDigit() != true &&
                    text.getOrNull(index + 1)?.isLetterOrDigit() != true

            val kept = text.indices.filterNot { index ->
                !text[index].isLetterOrDigit() && isSingleLetter(index - 1) && isSingleLetter(index + 1)
            }
            return NormalizedText(
                text = kept.map { text[it] }.joinToString(""),
                origin = kept.map { origin[it] }.toIntArray(),
            )
        }
    }
}

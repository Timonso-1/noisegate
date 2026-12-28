package dev.timonso.noisegate.core

/** Finds old messages. */
object ChatSearch {
    private val SPACES = Regex("\\s+")

    /** Whether [text] contains every word of [query], in any order and regardless of capitals. */
    fun matches(text: String, query: String): Boolean =
        query.split(SPACES).all { text.contains(it, ignoreCase = true) }
}

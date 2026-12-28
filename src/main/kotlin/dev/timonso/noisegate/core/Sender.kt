package dev.timonso.noisegate.core

/** The part of a chat line that names who wrote it, such as "<Steve>", "Steve:" or "TEAM | Steve >>". */
object Sender {
    /** Ends the sender. Not the "->" of private messages. */
    private val END = Regex(">>|:|(?<!-)>")
    private val PLAIN_NAME = Regex("[A-Za-z0-9_]+")

    /** Splits [text] into the sender and what was written. Null if no sender can be seen. */
    fun split(text: String): Pair<String, String>? {
        // Some servers put ">>" in front of the whole line, such as ">> TEAM | Steve >> hi".
        val message = text.trimStart().removePrefix(">>")
        val end = END.find(message) ?: return null
        return message.substring(0, end.range.first) to message.substring(end.range.last + 1)
    }

    /** Finds [name] as a whole word. */
    fun word(name: String): Regex =
        Regex("(?<![A-Za-z0-9_])${Regex.escape(name)}(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)

    /** Which of the [players] the sender of [text] names. */
    fun namedIn(text: String, players: Collection<String>): List<String> {
        val sender = split(text)?.first ?: return emptyList()
        return players.filter { it.isNotEmpty() && word(it).containsMatchIn(sender) }
    }

    /** A regular expression for every message with [name] in its sender, but not for those that only mention it. */
    fun patternFor(name: String): String {
        val escaped = if (PLAIN_NAME.matches(name)) name else Regex.escape(name)
        val part = "(?:->|[^>:])*?"
        return "^\\s*(?:>>)?$part(?<![A-Za-z0-9_])$escaped(?![A-Za-z0-9_])$part(?:>>|:|>)"
    }
}

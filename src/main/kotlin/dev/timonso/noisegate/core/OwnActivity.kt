package dev.timonso.noisegate.core

/** Recognises what concerns the player. */
object OwnActivity {
    /** Ends the part of a message that names the sender, such as "<Steve>", "Steve:" or "Steve >>". Not the "->" of private messages. */
    private val SENDER_END = Regex(">>|:|(?<!-)>")

    private val WHISPER_COMMANDS = setOf("msg", "tell", "w", "whisper", "pm")
    private val REPLY_COMMANDS = setOf("r", "reply")

    /**
     * Whether someone wrote [name] in the text of a message. The name of the sender does not count,
     * so own messages and lines such as "[+] Steve" are not mentions.
     */
    fun isMention(text: String, name: String): Boolean {
        if (name.isEmpty()) return false
        // Some servers put ">>" in front of the whole line, such as ">> TEAM | Steve >> hi".
        val message = text.trimStart().removePrefix(">>")
        val sender = SENDER_END.find(message) ?: return false
        val word = Regex("(?<![A-Za-z0-9_])${Regex.escape(name)}(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)
        return word.containsMatchIn(message.substring(sender.range.last + 1))
    }

    /** Whether a command without its slash sends a private message. */
    fun isPrivateMessage(command: String): Boolean {
        val parts = command.trim().split(Regex("\\s+"))
        return when (parts.first().substringAfter(':').lowercase()) {
            in WHISPER_COMMANDS -> parts.size > 2
            in REPLY_COMMANDS -> parts.size > 1
            else -> false
        }
    }
}

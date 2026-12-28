package dev.timonso.noisegate.core

/** Recognises what concerns the player. */
object OwnActivity {
    private val WHISPER_COMMANDS = setOf("msg", "tell", "w", "whisper", "pm")
    private val REPLY_COMMANDS = setOf("r", "reply")

    /**
     * Whether someone wrote [name] in the text of a message. The name of the sender does not count,
     * so own messages and lines such as "[+] Steve" are not mentions.
     */
    fun isMention(text: String, name: String): Boolean {
        if (name.isEmpty()) return false
        val written = Sender.split(text)?.second ?: return false
        return Sender.word(name).containsMatchIn(written)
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

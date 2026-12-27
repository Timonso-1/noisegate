package dev.timonso.noisegate.core

/** Counts how often the same message arrives within a short time. */
class RepeatDetector(private val now: () -> Long = System::currentTimeMillis) {

    private class Entry(var count: Int, var lastSeen: Long)

    private val recent = LinkedHashMap<String, Entry>()

    /** Registers a message and returns how often it has been seen in a row, 1 for a new one. */
    fun register(text: String, windowSeconds: Int): Int {
        val time = now()
        recent.values.removeIf { time - it.lastSeen > windowSeconds * 1000L }

        val entry = recent.remove(text) ?: Entry(0, time)
        entry.count++
        entry.lastSeen = time
        recent[text] = entry

        if (recent.size > MAX_ENTRIES) recent.remove(recent.keys.first())
        return entry.count
    }

    fun clear() = recent.clear()

    private companion object {
        const val MAX_ENTRIES = 50
    }
}

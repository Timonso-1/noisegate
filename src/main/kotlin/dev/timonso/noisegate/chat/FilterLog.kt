package dev.timonso.noisegate.chat

import java.time.LocalTime

/** Remembers the latest messages that were hidden or changed. Nothing is written to disk. */
object FilterLog {
    data class Entry(val time: LocalTime, val rules: List<String>, val text: String, val hidden: Boolean)

    private const val MAX_ENTRIES = 200
    private val stored = ArrayDeque<Entry>()

    /** Newest first. */
    val entries: List<Entry> get() = stored

    fun add(entry: Entry) {
        stored.addFirst(entry)
        if (stored.size > MAX_ENTRIES) stored.removeLast()
    }

    fun clear() = stored.clear()
}

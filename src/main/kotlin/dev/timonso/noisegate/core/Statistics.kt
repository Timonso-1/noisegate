package dev.timonso.noisegate.core

import java.time.LocalDate

/** Numbers about the chat. Only counts are kept, never the texts of messages. */
data class Counters(
    /** Everything that arrived, including hidden messages. */
    var messages: Int = 0,
    var hidden: Int = 0,
    var changed: Int = 0,
    var highlighted: Int = 0,
    var repeats: Int = 0,
    var mainChat: Int = 0,
    var sent: Int = 0,
    var commands: Int = 0,
    var privateSent: Int = 0,
    var mentions: Int = 0,
    /** How often each rule hid, changed or highlighted a message. */
    val rules: MutableMap<String, Int> = mutableMapOf(),
    /** How many messages each tab and window got. */
    val chats: MutableMap<String, Int> = mutableMapOf(),
) {
    /** A message arrived and the rules decided about it. */
    fun countMessage(verdict: Verdict, mentioned: Boolean) {
        messages++
        if (mentioned) mentions++
        if (verdict.hidden) hidden++
        if (verdict.edits.any { it.replacement != null }) changed++
        if (verdict.isHighlighted) highlighted++
        verdict.matchedRules.forEach { rules.increase(it) }
    }

    /** A message that is not hidden was added to the chat. */
    fun countShown(shownIn: Collection<String>, inMainChat: Boolean, repeated: Boolean) {
        if (inMainChat) mainChat++
        if (repeated) repeats++
        shownIn.toSet().forEach { chats.increase(it) }
    }

    fun countCommand(command: String) {
        commands++
        if (OwnActivity.isPrivateMessage(command)) privateSent++
    }

    private fun MutableMap<String, Int>.increase(key: String) {
        this[key] = (this[key] ?: 0) + 1
    }
}

/** The numbers of the current [day] and of all time. */
data class Statistics(var day: String = "", var today: Counters = Counters(), val total: Counters = Counters()) {
    /** Starts [today] again if it belongs to an earlier day. */
    fun startDay(date: LocalDate) {
        if (day == date.toString()) return
        day = date.toString()
        today = Counters()
    }

    fun count(date: LocalDate, change: Counters.() -> Unit) {
        startDay(date)
        today.change()
        total.change()
    }
}

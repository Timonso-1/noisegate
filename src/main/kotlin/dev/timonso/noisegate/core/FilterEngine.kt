package dev.timonso.noisegate.core

/** A change to a part of the message. [replacement] or [color] is null if that aspect stays as it is. */
data class TextEdit(val range: IntRange, val replacement: String?, val color: Int?)

/** The result of running all rules on one message. */
data class Verdict(
    val hidden: Boolean = false,
    val edits: List<TextEdit> = emptyList(),
    val highlightColor: Int? = null,
    val sound: Boolean = false,
    /** The rules that hid or changed the message, for the log. */
    val matchedRules: List<String> = emptyList(),
) {
    val isHighlighted: Boolean get() = highlightColor != null

    /** The message as plain text after all edits. */
    fun applyTo(text: String): String {
        val result = StringBuilder()
        var position = 0
        for (edit in edits) {
            result.append(text, position, edit.range.first)
            result.append(edit.replacement ?: text.substring(edit.range))
            position = edit.range.last + 1
        }
        return result.append(text, position, text.length).toString()
    }

    companion object {
        val UNCHANGED = Verdict()
    }
}

/** Runs messages through a list of rules, from top to bottom. */
class FilterEngine(rules: List<FilterRule>, playerName: String = "") {

    private class ActiveRule(val rule: FilterRule, val matcher: PatternMatcher)

    private val rules: List<ActiveRule> = rules
        .filter { it.enabled }
        .mapNotNull { rule ->
            val matcher = PatternMatcher.compile(
                rule.pattern, rule.mode, rule.ignoreCase, rule.catchEvasion, playerName,
            )
            matcher?.let { ActiveRule(rule, it) }
        }

    /** A rule without a name is called by its pattern in the log and the statistics. */
    private val FilterRule.label: String get() = name.ifBlank { pattern }

    fun evaluate(text: String, fromPlayer: Boolean): Verdict {
        val edits = mutableListOf<TextEdit>()
        val matched = mutableListOf<String>()
        var highlightColor: Int? = null
        var sound = false

        for (active in rules) {
            val rule = active.rule
            if (!rule.scope.includes(fromPlayer)) continue
            val ranges = active.matcher.find(text)
            if (ranges.isEmpty()) continue

            when (rule.action) {
                RuleAction.ALLOW -> break
                RuleAction.HIDE -> return Verdict(hidden = true, sound = rule.sound, matchedRules = matched + rule.label)
                RuleAction.CENSOR -> edits.addFree(ranges) { TextEdit(it, "*".repeat(it.count()), null) }
                RuleAction.REPLACE -> edits.addFree(ranges) { TextEdit(it, rule.replacement, null) }
                RuleAction.HIGHLIGHT -> {
                    edits.addFree(ranges) { TextEdit(it, null, rule.color) }
                    highlightColor = highlightColor ?: rule.color
                }
            }
            matched += rule.label
            sound = sound || rule.sound
        }
        return Verdict(false, edits.sortedBy { it.range.first }, highlightColor, sound, matched)
    }

    /** Adds edits for all ranges that no earlier rule has touched. */
    private fun MutableList<TextEdit>.addFree(ranges: List<IntRange>, edit: (IntRange) -> TextEdit) {
        for (range in ranges) {
            val taken = any { it.range.first <= range.last && range.first <= it.range.last }
            if (!taken) add(edit(range))
        }
    }
}

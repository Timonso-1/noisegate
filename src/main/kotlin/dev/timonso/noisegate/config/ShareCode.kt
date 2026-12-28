package dev.timonso.noisegate.config

import com.google.gson.Gson
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.NoisegateConfig
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Rules and tabs as a piece of text that can be sent to others. */
object ShareCode {
    class Shared(var rules: List<FilterRule> = emptyList(), var tabs: List<ChatTab> = emptyList())

    /** How much was new, and how much took the place of something else. */
    data class Added(val rules: Int, val tabs: Int, val replaced: Int = 0)

    private const val PREFIX = "NG1:"
    private const val MAX_BYTES = 1 shl 20
    private val gson = Gson()

    fun encode(config: NoisegateConfig): String = encode(config.rules, config.tabs)

    fun encode(rules: List<FilterRule>, tabs: List<ChatTab>): String {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).use { it.write(gson.toJson(Shared(rules, tabs)).toByteArray()) }
        return PREFIX + Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    /** Returns null if [code] is not one of this mod. */
    fun decode(code: String): Shared? {
        val text = code.filterNot { it.isWhitespace() }
        if (!text.startsWith(PREFIX)) return null
        return try {
            val packed = Base64.getDecoder().decode(text.removePrefix(PREFIX))
            val bytes = GZIPInputStream(ByteArrayInputStream(packed)).use { it.readNBytes(MAX_BYTES + 1) }
            if (bytes.size > MAX_BYTES) return null
            val shared = gson.fromJson(bytes.decodeToString(), Shared::class.java)
            // Copying runs Kotlin's null checks, as for the config file.
            Shared(shared.rules.map { it.copy() }, shared.tabs.map { it.duplicate() })
        } catch (_: Exception) {
            null
        }
    }

    /** Whether [rule] is not there yet. Switched on or off does not make a difference. */
    fun isNew(config: NoisegateConfig, rule: FilterRule): Boolean =
        config.rules.none { it.copy(enabled = true) == rule.copy(enabled = true) }

    /** Whether [tab] is not there yet, wherever its window may be. */
    fun isNew(config: NoisegateConfig, tab: ChatTab): Boolean =
        config.tabs.none { it.copy(enabled = true, window = null) == tab.copy(enabled = true, window = null) }

    /** Where in [config] there is something of the same name as [rule] that differs from it, or -1. */
    fun indexToReplace(config: NoisegateConfig, rule: FilterRule): Int =
        if (!isNew(config, rule)) -1 else config.rules.indexOfFirst { it.label.equals(rule.label, ignoreCase = true) }

    fun indexToReplace(config: NoisegateConfig, tab: ChatTab): Int =
        if (!isNew(config, tab)) -1 else config.tabs.indexOfFirst { it.name.equals(tab.name, ignoreCase = true) }

    /**
     * Adds what is not there yet. A rule or tab takes the place of one with the same name,
     * everything else stays as it is.
     */
    fun addTo(config: NoisegateConfig, shared: Shared): Added {
        var replaced = 0
        var rules = 0
        var tabs = 0
        // What was put in just now is not replaced again by the next one of the same name.
        val newRules = mutableSetOf<Int>()
        val newTabs = mutableSetOf<Int>()
        for (rule in shared.rules.filter { isNew(config, it) }) {
            val index = indexToReplace(config, rule)
            if (index >= 0 && newRules.add(index)) {
                config.rules[index] = rule
                replaced++
            } else {
                newRules.add(config.rules.size)
                config.rules.add(rule)
                rules++
            }
        }
        for (tab in shared.tabs.filter { isNew(config, it) }) {
            val index = indexToReplace(config, tab)
            if (index >= 0 && newTabs.add(index)) {
                config.tabs[index] = tab
                replaced++
            } else {
                newTabs.add(config.tabs.size)
                config.tabs.add(tab)
                tabs++
            }
        }
        return Added(rules, tabs, replaced)
    }
}

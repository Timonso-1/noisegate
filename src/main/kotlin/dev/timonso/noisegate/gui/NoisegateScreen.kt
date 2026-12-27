package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.FilterLog
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.NoisegateConfig
import dev.timonso.noisegate.core.PatternMatcher
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import java.net.URI
import java.time.format.DateTimeFormatter

/** The main screen with the pages for rules, tabs, the log and the options. */
class NoisegateScreen(parent: Screen?) : PanelScreen(text("title"), parent) {
    private enum class Page { RULES, TABS, LOG, OPTIONS }

    private var page = Page.RULES
    private var scroll = 0
    private var maxScroll = 0

    private val config get() = Noisegate.config
    private val listTop: Int get() = top + 46
    private val visibleRows: Int get() = ((bottom - 28 - listTop) / ROW_HEIGHT).coerceAtLeast(1)

    override fun build() {
        add(
            FlatButton(right - 60, top + 5, 60, 16, onOff(config.enabled), { config.enabled }) {
                change { enabled = !enabled }
            },
        )
        buildNavigation()
        when (page) {
            Page.RULES -> buildRules()
            Page.TABS -> buildTabs()
            Page.LOG -> buildLog()
            Page.OPTIONS -> buildOptions()
        }
        addFooterButton(Component.literal("GitHub"), left + (contentWidth - FOOTER_BUTTON_WIDTH) / 2) {
            ConfirmLinkScreen.confirmLinkNow(this, GITHUB, true)
        }
        addFooterButton(CommonComponents.GUI_DONE, right - FOOTER_BUTTON_WIDTH, onClick = ::onClose)
    }

    private fun buildNavigation() {
        val buttonWidth = (contentWidth - 6) / Page.entries.size
        Page.entries.forEachIndexed { index, target ->
            val label = text("page.${target.name.lowercase()}")
            add(
                FlatButton(left + index * (buttonWidth + 2), top + 26, buttonWidth, 16, label, { page == target }) {
                    page = target
                    scroll = 0
                    rebuildWidgets()
                },
            )
        }
    }

    // Rules

    private fun buildRules() {
        if (config.rules.isEmpty()) drawText(text("rules.empty").string, left, listTop + 6, Theme.TEXT_MUTED)

        forEachVisible(config.rules) { index, rule, y ->
            add(FlatButton(left + 3, y + 4, 26, 14, onOff(rule.enabled), { rule.enabled }) { change { rule.enabled = !rule.enabled } })
            val textWidth = contentWidth - 34 - ACTIONS_WIDTH
            drawText(rule.name.ifBlank { rule.pattern }, left + 34, y + 3, maxWidth = textWidth)
            if (isValid(rule)) {
                val summary = listOf("action.${rule.action.name}", "mode.${rule.mode.name}", "scope.${rule.scope.name}")
                    .joinToString(" · ") { text(it.lowercase()).string }
                drawText(summary, left + 34, y + 13, Theme.TEXT_MUTED, textWidth)
            } else {
                drawText(text("rules.invalid").string, left + 34, y + 13, Theme.DANGER, textWidth)
            }
            addListActions(config.rules, index, y) { editRule(index) }
        }
        addFooterButton(text("rules.add"), left) { editRule(null) }
    }

    private fun isValid(rule: FilterRule): Boolean =
        PatternMatcher.compile(rule.pattern, rule.mode, playerName = Noisegate.playerName) != null

    private fun editRule(index: Int?) {
        val draft = index?.let { config.rules[it].copy() } ?: FilterRule()
        minecraft.gui.setScreen(RuleEditorScreen(this, draft) { saved -> change { rules.store(index, saved) } })
    }

    // Tabs

    private fun buildTabs() {
        add(FlatButton(right - 154, top + 5, 90, 16, text("layout.title")) { minecraft.gui.setScreen(LayoutScreen(this)) })
        forEachVisible(config.tabs) { index, tab, y ->
            val textWidth = contentWidth - 6 - ACTIONS_WIDTH
            drawText(tab.name, left + 5, y + 3, maxWidth = textWidth)
            val summary = buildList {
                if (tab.window != null) add(text("tabs.window").string)
                add(text("scope.${tab.scope.name.lowercase()}").string)
                if (tab.onlyHighlighted) add(text("tabs.only_highlighted").string)
                if (tab.pattern.isNotBlank()) add("\"${tab.pattern}\"")
            }
            drawText(summary.joinToString(" · "), left + 5, y + 13, Theme.TEXT_MUTED, textWidth)
            addListActions(config.tabs, index, y) { editTab(index) }
        }
        addFooterButton(text("tabs.add"), left) { editTab(null) }
    }

    private fun editTab(index: Int?) {
        val draft = index?.let { config.tabs[it].duplicate() } ?: ChatTab()
        minecraft.gui.setScreen(TabEditorScreen(this, draft) { saved -> change { tabs.store(index, saved) } })
    }

    // Log

    private fun buildLog() {
        val entries = FilterLog.entries
        if (entries.isEmpty()) drawText(text("log.empty").string, left, listTop + 6, Theme.TEXT_MUTED)

        forEachVisible(entries) { _, entry, y ->
            val textWidth = contentWidth - 60
            val kind = text(if (entry.hidden) "log.hidden" else "log.changed").string
            drawText("${entry.time.format(CLOCK)} · $kind · ${entry.rules.joinToString()}", left + 5, y + 3, Theme.TEXT_MUTED, textWidth)
            drawText(entry.text.replace('\n', ' '), left + 5, y + 13, maxWidth = textWidth)
            add(
                FlatButton(right - 48, y + 4, 45, 14, text("log.copy")) {
                    minecraft.keyboardHandler.clipboard = entry.text
                }.withTooltip(Component.literal(entry.text)),
            )
        }
        addFooterButton(text("log.clear"), left) {
            FilterLog.clear()
            scroll = 0
            rebuildWidgets()
        }
    }

    // Options

    private fun buildOptions() {
        val rows = listOf<Triple<String, () -> Component, () -> Unit>>(
            Triple("tabs", { onOff(config.showTabs) }, { config.showTabs = !config.showTabs }),
            Triple("timestamps", { onOff(config.timestamps) }, { config.timestamps = !config.timestamps }),
            Triple("merge", { onOff(config.mergeRepeats) }, { config.mergeRepeats = !config.mergeRepeats }),
            Triple("merge_window", { text("options.seconds", config.mergeWindowSeconds) }, {
                val next = MERGE_WINDOWS.firstOrNull { it > config.mergeWindowSeconds }
                config.mergeWindowSeconds = next ?: MERGE_WINDOWS.first()
            }),
        )
        forEachVisible(rows) { _, (key, value, toggle), y ->
            drawText(text("options.$key").string, left + 5, y + 3, maxWidth = contentWidth - 75)
            drawText(text("options.$key.info").string, left + 5, y + 13, Theme.TEXT_MUTED, contentWidth - 75)
            add(FlatButton(right - 63, y + 4, 60, 14, value()) { change { toggle() } })
        }
    }

    // Shared parts

    /** Lays out the rows of [items] that fit on the screen at the current scroll position. */
    private fun <T> forEachVisible(items: List<T>, row: (index: Int, item: T, y: Int) -> Unit) {
        maxScroll = (items.size - visibleRows).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)
        for (index in scroll until minOf(scroll + visibleRows, items.size)) {
            val y = listTop + (index - scroll) * ROW_HEIGHT
            drawBox(left, y, contentWidth, ROW_HEIGHT - 2, Theme.ROW)
            row(index, items[index], y)
        }
        if (maxScroll > 0) {
            val trackHeight = visibleRows * ROW_HEIGHT - 2
            val thumbHeight = (trackHeight * visibleRows / items.size).coerceAtLeast(8)
            drawBox(right + 3, listTop + (trackHeight - thumbHeight) * scroll / maxScroll, 2, thumbHeight, Theme.ACCENT)
        }
    }

    private fun <T> addListActions(items: MutableList<T>, index: Int, y: Int, onEdit: () -> Unit) {
        fun addAction(position: Int, symbol: String, key: String, color: Int = Theme.TEXT, onClick: () -> Unit) =
            add(
                FlatButton(right - ACTIONS_WIDTH + position * 17, y + 4, 15, 14, Component.literal(symbol), textColor = color, onClick = onClick)
                    .withTooltip(text("action.$key")),
            )

        addAction(0, "↑", "move_up") { change { items.add(index - 1, items.removeAt(index)) } }.active = index > 0
        addAction(1, "↓", "move_down") { change { items.add(index + 1, items.removeAt(index)) } }.active = index < items.lastIndex
        addAction(2, "✎", "edit", onClick = onEdit)
        addAction(3, "✕", "delete", Theme.DANGER) { change { items.removeAt(index) } }
    }

    private fun addFooterButton(label: Component, x: Int, onClick: () -> Unit) {
        add(FlatButton(x, bottom - 22, FOOTER_BUTTON_WIDTH, 16, label, onClick = onClick))
    }

    private fun onOff(on: Boolean): Component = if (on) CommonComponents.OPTION_ON else CommonComponents.OPTION_OFF

    private fun change(edit: NoisegateConfig.() -> Unit) {
        config.edit()
        Noisegate.saveAndApply()
        rebuildWidgets()
    }

    private fun <T> MutableList<T>.store(index: Int?, item: T) {
        if (index == null) add(item) else this[index] = item
    }

    override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        val target = (scroll - scrollY.toInt()).coerceIn(0, maxScroll)
        if (target != scroll) {
            scroll = target
            rebuildWidgets()
        }
        return true
    }

    private companion object {
        const val ROW_HEIGHT = 25
        const val ACTIONS_WIDTH = 69
        const val FOOTER_BUTTON_WIDTH = 80
        val GITHUB: URI = URI.create("https://github.com/Timonso-1")
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
        val MERGE_WINDOWS = listOf(10, 30, 60, 300)
    }
}

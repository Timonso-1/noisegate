package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.FilterLog
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.HexColor
import dev.timonso.noisegate.core.NoisegateConfig
import dev.timonso.noisegate.core.PatternMatcher
import dev.timonso.noisegate.core.RuleAction
import dev.timonso.noisegate.core.Timestamp
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import java.net.URI
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** The main screen with the pages for rules, tabs, the log and the options. */
class NoisegateScreen(parent: Screen?) : PanelScreen(text("title"), parent) {
    private enum class Page(val icon: Icon) { RULES(Icon.RULES), TABS(Icon.TABS), LOG(Icon.LOG), OPTIONS(Icon.OPTIONS) }

    private var page = Page.RULES
    private var scroll = 0
    private var maxScroll = 0

    private val config get() = Noisegate.config
    private val isWide: Boolean get() = panelWidth >= 380
    override val sidebarWidth: Int get() = if (panelWidth >= 600) 140 else if (isWide) 120 else 30
    private val listTop: Int get() = top + 38
    private val visibleRows: Int get() = ((bottom - 30 - listTop) / ROW_HEIGHT).coerceAtLeast(1)

    override fun build() {
        buildSidebar()
        drawText(text("page.${page.name.lowercase()}").string, left, top + 10)
        when (page) {
            Page.RULES -> buildRules()
            Page.TABS -> buildTabs()
            Page.LOG -> buildLog()
            Page.OPTIONS -> buildOptions()
        }
        val doneWidth = 70
        add(FlatButton(right - doneWidth, bottom - 24, doneWidth, 16, CommonComponents.GUI_DONE, onClick = ::onClose))
    }

    private fun buildSidebar() {
        val x = panelLeft + 5
        val itemWidth = sidebarWidth - 10
        draw {
            Icon.LOGO_BUBBLE.draw(it, x + 2, top + 8, Theme.TEXT)
            Icon.LOGO_BARS.draw(it, x + 2, top + 8, Theme.ACCENT)
        }
        if (isWide) drawText(title.string, x + 23, top + 11)

        Page.entries.forEachIndexed { index, target ->
            val label = text("page.${target.name.lowercase()}")
            add(
                NavigationButton(x, top + 32 + index * 22, itemWidth, label, target.icon, isWide, { page == target }) {
                    page = target
                    scroll = 0
                    rebuildWidgets()
                },
            )
        }

        add(
            NavigationButton(x, bottom - 47, itemWidth, Component.literal("GitHub"), Icon.LINK, isWide) {
                ConfirmLinkScreen.confirmLinkNow(this, GITHUB, true)
            },
        )
        val switchX = if (isWide) x + itemWidth - ToggleButton.WIDTH - 3 else panelLeft + (sidebarWidth - ToggleButton.WIDTH) / 2
        if (isWide) drawText(text("filter").string, x + 7, bottom - 18, Theme.TEXT_MUTED)
        add(ToggleButton(switchX, bottom - 20, text("filter"), { config.enabled }) { change { enabled = !enabled } })
    }

    /** The line below the page title. */
    private fun describe(key: String, maxWidth: Int) = drawText(text(key).string, left, top + 22, Theme.TEXT_MUTED, maxWidth)

    /** Adds a button in the top right corner, [offset] pixels away from the edge. Returns its width. */
    private fun addHeaderButton(label: Component, icon: Icon, style: ButtonStyle, offset: Int = 0, onClick: () -> Unit): Int {
        val buttonWidth = FlatButton.widthFor(label, hasIcon = true)
        add(FlatButton(right - offset - buttonWidth, top + 10, buttonWidth, 18, label, icon, style, onClick = onClick))
        return buttonWidth
    }

    // Rules

    private fun buildRules() {
        val buttonWidth = addHeaderButton(text("rules.add"), Icon.ADD, ButtonStyle.PRIMARY) { editRule(null) }
        describe("page.rules.info", contentWidth - buttonWidth - 6)
        if (config.rules.isEmpty()) drawEmpty(Icon.RULES, "rules.empty")

        forEachVisible(config.rules) { index, rule, y ->
            val valid = isValid(rule)
            val color = when {
                !valid -> Theme.DANGER
                !rule.enabled -> Theme.TEXT_MUTED
                rule.action == RuleAction.HIGHLIGHT -> Theme.opaque(rule.color)
                else -> Theme.ACCENT
            }
            val summary = if (valid) {
                listOf("action.${rule.action.name}", "mode.${rule.mode.name}.short", "scope.${rule.scope.name}")
                    .joinToString(" · ") { text(it.lowercase()).string }
            } else {
                text("rules.invalid").string
            }
            val spaceForButtons = ACTIONS_WIDTH + ToggleButton.WIDTH + 8
            drawRow(y, Icon.of(rule.action), color, rule.name.ifBlank { rule.pattern }, summary, spaceForButtons, rule.pattern)

            addListActions(config.rules, index, y, right - spaceForButtons) { editRule(index) }
            add(
                ToggleButton(right - ToggleButton.WIDTH - 5, y + 8, Component.literal(rule.name), { rule.enabled }) {
                    change { rule.enabled = !rule.enabled }
                },
            )
        }
    }

    private fun isValid(rule: FilterRule): Boolean =
        PatternMatcher.compile(rule.pattern, rule.mode, playerName = Noisegate.playerName) != null

    private fun editRule(index: Int?) {
        val draft = index?.let { config.rules[it].copy() } ?: FilterRule()
        minecraft.gui.setScreen(RuleEditorScreen(this, draft) { saved -> change { rules.store(index, saved) } })
    }

    // Tabs

    private fun buildTabs() {
        val addWidth = addHeaderButton(text("tabs.add"), Icon.ADD, ButtonStyle.PRIMARY) { editTab(null) }
        val arrangeWidth = addHeaderButton(text("layout.title"), Icon.MOVE, ButtonStyle.NORMAL, addWidth + 4) {
            minecraft.gui.setScreen(LayoutScreen(this))
        }
        describe("page.tabs.info", contentWidth - addWidth - arrangeWidth - 10)

        // The main chat is always the first row and can neither be hidden nor deleted.
        forEachVisible(listOf(null) + config.tabs) { row, tab, y ->
            if (tab == null) {
                val state = text(if (config.mainChat == null) "main_chat.info" else "main_chat.moved").string
                drawRow(y, Icon.LOG, Theme.MAIN_CHAT, text("main_chat").string, state, 24)
                addIconButton(right - 21, y + 6, Icon.MOVE, text("layout.title")) { minecraft.gui.setScreen(LayoutScreen(this)) }
            } else {
                buildTabRow(row - 1, tab, y)
            }
        }
    }

    private fun buildTabRow(index: Int, tab: ChatTab, y: Int) {
        val isWindow = tab.window != null
        val summary = buildList {
            add(text(if (isWindow) "tabs.window" else "editor.tab_only").string)
            add(text("scope.${tab.scope.name.lowercase()}").string)
            if (tab.onlyHighlighted) add(text("tabs.only_highlighted").string)
            if (tab.pattern.isNotBlank() && !showsPatterns) add("\"${tab.pattern}\"")
        }
        val spaceForButtons = ACTIONS_WIDTH + ToggleButton.WIDTH + 8
        val icon = if (isWindow) Icon.WINDOW else Icon.TABS
        val color = if (tab.enabled) Theme.ACCENT else Theme.TEXT_MUTED
        drawRow(y, icon, color, tab.name, summary.joinToString(" · "), spaceForButtons, tab.pattern)

        addListActions(config.tabs, index, y, right - spaceForButtons) { editTab(index) }
        add(
            ToggleButton(right - ToggleButton.WIDTH - 5, y + 8, Component.literal(tab.name), { tab.enabled }) {
                change { tab.enabled = !tab.enabled }
            },
        )
    }

    private fun editTab(index: Int?) {
        val draft = index?.let { config.tabs[it].duplicate() } ?: ChatTab()
        minecraft.gui.setScreen(TabEditorScreen(this, draft) { saved -> change { tabs.store(index, saved) } })
    }

    // Log

    private fun buildLog() {
        val entries = FilterLog.entries
        var buttonWidth = 0
        if (entries.isEmpty()) {
            drawEmpty(Icon.LOG, "log.empty")
        } else {
            buttonWidth = addHeaderButton(text("log.clear"), Icon.DELETE, ButtonStyle.NORMAL) {
                FilterLog.clear()
                scroll = 0
                rebuildWidgets()
            }
        }
        describe("page.log.info", contentWidth - buttonWidth - 6)

        forEachVisible(entries) { _, entry, y ->
            val icon = if (entry.hidden) Icon.HIDE else Icon.CENSOR
            val details = "${entry.time.format(CLOCK)} · ${entry.rules.joinToString()}"
            drawRow(y, icon, if (entry.hidden) Theme.DANGER else Theme.ACCENT, entry.text.replace('\n', ' '), details, 24)
            addIconButton(right - 21, y + 6, Icon.COPY, text("log.copy")) { minecraft.keyboardHandler.clipboard = entry.text }
                .withTooltip(Component.literal(entry.text))
        }
    }

    // Options

    /** A row of the page. [addControl] gets the y position of the row and adds a switch or something similar. */
    private class Option(val key: String, val icon: Icon, val isOn: Boolean = true, val addControl: (y: Int) -> Unit)

    private fun switchOption(key: String, icon: Icon, isOn: Boolean, toggle: NoisegateConfig.() -> Unit) = Option(key, icon, isOn) { y ->
        add(ToggleButton(right - ToggleButton.WIDTH - 5, y + 8, text("options.$key"), { isOn }) { change(toggle) })
    }

    private fun buildOptions() {
        describe("page.options.info", contentWidth)
        val options = buildList<Option> {
            add(switchOption("tabs", Icon.TABS, config.showTabs) { showTabs = !showTabs })
            add(switchOption("merge", Icon.MERGE, config.mergeRepeats) { mergeRepeats = !mergeRepeats })
            add(Option("merge_window", Icon.TIMER, addControl = ::addMergeWindow))
            add(switchOption("timestamps", Icon.CLOCK, config.timestamps) { timestamps = !timestamps })
            if (config.timestamps) {
                add(switchOption("twelve_hours", Icon.CLOCK, config.timestampTwelveHours) { timestampTwelveHours = !timestampTwelveHours })
                add(switchOption("timestamp_seconds", Icon.TIMER, config.timestampSeconds) { timestampSeconds = !timestampSeconds })
                add(Option("timestamp_color", Icon.COLOR, addControl = ::addTimestampColor))
            }
        }
        forEachVisible(options) { _, option, y ->
            val info = if (option.key == "timestamp_color") "" else text("options.${option.key}.info").string
            drawRow(y, option.icon, if (option.isOn) Theme.ACCENT else Theme.TEXT_MUTED, text("options.${option.key}").string, info, 50)
            option.addControl(y)
        }
    }

    private fun addMergeWindow(y: Int) {
        val next = MERGE_WINDOWS.firstOrNull { it > config.mergeWindowSeconds } ?: MERGE_WINDOWS.first()
        val value = text("options.seconds", config.mergeWindowSeconds)
        add(FlatButton(right - 45, y + 6, 40, 16, value) { change { mergeWindowSeconds = next } })
    }

    /** A sample of the time, some colours to choose from and a field for any other colour. */
    private fun addTimestampColor(y: Int) {
        draw {
            val sample = Timestamp.format(LocalTime.now(), config.timestampTwelveHours, config.timestampSeconds)
            it.text(font, "[$sample]", left + 30, y + 16, Theme.opaque(config.timestampColor), false)
        }
        val fieldWidth = 58
        addInput(right - fieldWidth - 5, y + 6, fieldWidth, 16, text("options.timestamp_color"), HexColor.format(config.timestampColor)) {
            val color = HexColor.parse(it)
            if (color != null && color != config.timestampColor) {
                // Without rebuilding the widgets, otherwise the field would lose the focus while typing.
                config.timestampColor = color
                Noisegate.saveAndApply()
            }
        }
        val space = contentWidth - 30 - SAMPLE_WIDTH - fieldWidth - 10
        val colors = Theme.TIMESTAMP_COLORS.take(space / 17)
        val start = right - fieldWidth - 10 - colors.size * 17
        colors.forEachIndexed { index, color ->
            add(ColorButton(start + index * 17, y + 6, 16, color, { config.timestampColor == color }) { change { timestampColor = color } })
        }
    }

    // Shared parts

    /** Lays out the rows of [items] that fit on the screen at the current scroll position. */
    private fun <T> forEachVisible(items: List<T>, row: (index: Int, item: T, y: Int) -> Unit) {
        maxScroll = (items.size - visibleRows).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)
        for (index in scroll until minOf(scroll + visibleRows, items.size)) {
            row(index, items[index], listTop + (index - scroll) * ROW_HEIGHT)
        }
        if (maxScroll > 0) {
            val trackHeight = visibleRows * ROW_HEIGHT - 2
            val thumbHeight = (trackHeight * visibleRows / items.size).coerceAtLeast(8)
            val thumbY = listTop + (trackHeight - thumbHeight) * scroll / maxScroll
            draw {
                it.fill(right + 4, listTop, right + 6, listTop + trackHeight, Theme.CARD)
                it.fill(right + 4, thumbY, right + 6, thumbY + thumbHeight, Theme.ACCENT)
            }
        }
    }

    /** Whether the rows are wide enough to show the pattern next to the name. */
    private val showsPatterns: Boolean get() = contentWidth >= 480

    /** A card with an icon, a name and details. [reserved] is the space on the right for buttons. */
    private fun drawRow(y: Int, icon: Icon, color: Int, name: String, details: String, reserved: Int, pattern: String = "") {
        draw { it.fillRounded(left, y, contentWidth, ROW_HEIGHT - 2, Theme.CARD) }
        drawTile(icon, left + 4, y + 4, color)
        var textWidth = contentWidth - 30 - reserved
        if (pattern.isNotBlank() && showsPatterns) {
            val patternWidth = textWidth / 2 - 8
            textWidth /= 2
            val x = left + 30 + textWidth
            val shown = font.shorten(pattern, patternWidth - 10)
            draw { it.fillRounded(x, y + 6, font.width(shown) + 10, 16, Theme.FIELD) }
            drawText(shown, x + 5, y + 10, Theme.TEXT_MUTED, patternWidth)
        }
        drawText(name, left + 30, y + 5, maxWidth = textWidth)
        drawText(details, left + 30, y + 16, Theme.TEXT_MUTED, textWidth)
    }

    private fun drawEmpty(icon: Icon, key: String) {
        val message = font.shorten(text(key).string, contentWidth)
        val center = left + contentWidth / 2
        val y = (listTop + bottom - 30) / 2 - 18
        drawTile(icon, center - 10, y, Theme.TEXT_MUTED)
        drawText(message, center - font.width(message) / 2, y + 26, Theme.TEXT_MUTED)
    }

    private fun addIconButton(x: Int, y: Int, icon: Icon, label: Component, color: Int = Theme.TEXT_MUTED, onClick: () -> Unit) =
        add(FlatButton(x, y, 16, 16, label, icon, ButtonStyle.QUIET, color = color, showLabel = false, onClick = onClick))
            .withTooltip(label)

    private fun <T> addListActions(items: MutableList<T>, index: Int, y: Int, x: Int, onEdit: () -> Unit) {
        fun addAction(position: Int, icon: Icon, key: String, color: Int = Theme.TEXT_MUTED, onClick: () -> Unit) =
            addIconButton(x + position * 17, y + 6, icon, text("action.$key"), color, onClick)

        addAction(0, Icon.UP, "move_up") { change { items.add(index - 1, items.removeAt(index)) } }.active = index > 0
        addAction(1, Icon.DOWN, "move_down") { change { items.add(index + 1, items.removeAt(index)) } }.active = index < items.lastIndex
        addAction(2, Icon.EDIT, "edit", onClick = onEdit)
        addAction(3, Icon.DELETE, "delete", Theme.DANGER) { change { items.removeAt(index) } }
    }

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
        const val ROW_HEIGHT = 30
        const val ACTIONS_WIDTH = 68
        const val SAMPLE_WIDTH = 80
        val GITHUB: URI = URI.create("https://github.com/Timonso-1")
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
        val MERGE_WINDOWS = listOf(10, 30, 60, 300)
    }
}

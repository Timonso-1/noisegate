package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.ChatHistory
import dev.timonso.noisegate.chat.MessageInfo
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.MatchMode
import dev.timonso.noisegate.core.MessageScope
import dev.timonso.noisegate.core.PatternMatcher
import dev.timonso.noisegate.core.TabFilter
import dev.timonso.noisegate.core.WindowPlacement
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

/** Edits a chat tab or window and shows how many of the latest messages it contains. */
class TabEditorScreen(
    parent: Screen,
    private val tab: ChatTab,
    private val onSave: (ChatTab) -> Unit,
) : EditorScreen(text("editor.tab"), Icon.TABS, parent) {

    /** Kept while the window is switched off, so switching it on again restores its place. */
    private val placement = tab.window ?: WindowPlacement()
    private var resultY = 0
    private var result = ""
    private var example = ""

    override val iconColor: Int get() = Theme.opaque(tab.color)

    override fun buildForm() {
        addInput(fieldLeft, nextRow("editor.name"), fieldWidth, fieldHeight, text("editor.name"), tab.name) {
            tab.name = it
            updateSaveButton()
        }
        addChoices(nextRow("editor.messages"), "scope", MessageScope.entries, tab.scope, ".short") { tab.scope = it }
        addPatternRow(tab.pattern, exampleFor(tab.mode), { tab.patterns }, tab::replacePatterns, ::isValidPattern) {
            tab.pattern = it
            updateResult()
        }
        addChoices(nextRow("editor.match"), "mode", MatchMode.entries, tab.mode, ".short") { tab.mode = it }

        addColorRow({ tab.color }) { tab.color = it }

        val switches = nextRow("editor.options")
        addSwitch(switches, 0, 3, "tabs.window", Icon.WINDOW, tab.window != null) { tab.window = if (it) placement else null }
        addSwitch(switches, 1, 3, "tabs.also_in_chat", Icon.COPY, tab.alsoInMainChat) { tab.alsoInMainChat = it }
            .active = tab.window != null
        addSwitch(switches, 2, 3, "tabs.only_highlighted", Icon.HIGHLIGHT, tab.onlyHighlighted) { tab.onlyHighlighted = it }

        resultY = switches + fieldHeight + 6
        updateResult()
    }

    private fun updateResult() {
        updateSaveButton()
        if (!isPatternValid()) {
            result = text("rules.invalid").string
            example = ""
            return
        }
        val filter = TabFilter(tab, Noisegate.playerName)
        val messages = ChatHistory.messages.map { it.info }
        val matching = messages.filter { filter.shows(it.text, it.fromPlayer, it.highlighted) }
        result = text("tabs.preview", matching.size, messages.size).string
        example = matching.lastOrNull()?.text?.replace('\n', ' ') ?: explainNoMatch(filter, messages)
    }

    /** Names the setting that keeps out messages which match the pattern. Empty if there are none. */
    private fun explainNoMatch(filter: TabFilter, messages: List<MessageInfo>): String {
        val matching = messages.filter { filter.matchesPattern(it.text) }
        val inScope = matching.filter { tab.scope.includes(it.fromPlayer) }
        return when {
            matching.isEmpty() -> ""
            inScope.isEmpty() -> text("tabs.preview.wrong_scope", matching.size).string
            else -> text("tabs.preview.not_highlighted", inScope.size).string
        }
    }

    private fun isValidPattern(pattern: String): Boolean =
        PatternMatcher.compile(pattern, tab.mode, playerName = Noisegate.playerName) != null

    private fun isPatternValid(): Boolean = tab.patterns.all(::isValidPattern)

    override fun canSave(): Boolean = tab.name.isNotBlank() && isPatternValid()

    override fun save() {
        tab.replacePatterns(tab.patterns)
        onSave(tab)
    }

    override fun drawAboveWidgets(graphics: GuiGraphicsExtractor) {
        super.drawAboveWidgets(graphics)
        val color = if (isPatternValid()) Theme.ACCENT else Theme.DANGER
        graphics.text(font, font.plainSubstrByWidth(result, fieldWidth), fieldLeft, resultY, color, false)
        graphics.text(font, font.plainSubstrByWidth(example, fieldWidth), fieldLeft, resultY + 11, Theme.TEXT_MUTED, false)
    }
}

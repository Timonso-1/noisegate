package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.ChatHistory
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
) : EditorScreen(text("editor.tab"), parent) {

    /** Kept while the window is switched off, so switching it on again restores its place. */
    private val placement = tab.window ?: WindowPlacement()
    private var resultY = 0
    private var result = ""
    private var example = ""

    override fun buildForm() {
        addInput(fieldLeft, nextRow("editor.name"), fieldWidth, text("editor.name"), tab.name) {
            tab.name = it
            updateSaveButton()
        }
        addChoice(nextRow("editor.messages"), 0, 1, "scope", MessageScope.entries, tab.scope) { tab.scope = it }
        addInput(fieldLeft, nextRow("editor.pattern"), fieldWidth, text("editor.pattern"), tab.pattern, exampleFor(tab.mode)) {
            tab.pattern = it
            updateResult()
        }
        addChoice(nextRow("editor.match"), 0, 1, "mode", MatchMode.entries, tab.mode) { tab.mode = it }

        val switches = nextRow("editor.options")
        addSwitch(switches, 0, 3, "tabs.window", tab.window != null) { tab.window = if (it) placement else null }
        addSwitch(switches, 1, 3, "tabs.also_in_chat", tab.alsoInMainChat) { tab.alsoInMainChat = it }
            .active = tab.window != null
        addSwitch(switches, 2, 3, "tabs.only_highlighted", tab.onlyHighlighted) { tab.onlyHighlighted = it }

        resultY = switches + 22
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
        example = matching.lastOrNull()?.text?.replace('\n', ' ').orEmpty()
    }

    private fun isPatternValid(): Boolean =
        tab.pattern.isBlank() || PatternMatcher.compile(tab.pattern, tab.mode, playerName = Noisegate.playerName) != null

    override fun canSave(): Boolean = tab.name.isNotBlank() && isPatternValid()

    override fun save() = onSave(tab)

    override fun drawAboveWidgets(graphics: GuiGraphicsExtractor) {
        val color = if (isPatternValid()) Theme.ACCENT else Theme.DANGER
        graphics.text(font, font.plainSubstrByWidth(result, fieldWidth), fieldLeft, resultY, color, false)
        graphics.text(font, font.plainSubstrByWidth(example, fieldWidth), fieldLeft, resultY + 11, Theme.TEXT_MUTED, false)
    }
}

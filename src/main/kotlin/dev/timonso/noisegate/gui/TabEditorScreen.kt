package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.MatchMode
import dev.timonso.noisegate.core.MessageScope
import dev.timonso.noisegate.core.PatternMatcher
import net.minecraft.client.gui.screens.Screen

/** Edits one chat tab. */
class TabEditorScreen(
    parent: Screen,
    private val tab: ChatTab,
    private val onSave: (ChatTab) -> Unit,
) : EditorScreen(text("editor.tab"), parent) {

    override fun buildForm() {
        addInput(fieldLeft, nextRow("editor.name"), fieldWidth, text("editor.name"), tab.name) {
            tab.name = it
            updateSaveButton()
        }
        addChoice(nextRow("editor.messages"), 0, 1, "scope", MessageScope.entries, tab.scope) { tab.scope = it }
        addInput(fieldLeft, nextRow("editor.pattern"), fieldWidth, text("editor.pattern"), tab.pattern, text("editor.optional")) {
            tab.pattern = it
            updateSaveButton()
        }
        addChoice(nextRow("editor.match"), 0, 1, "mode", MatchMode.entries, tab.mode) { tab.mode = it }
        addSwitch(nextRow("editor.options"), 0, 1, "tabs.only_highlighted", tab.onlyHighlighted) { tab.onlyHighlighted = it }
    }

    override fun canSave(): Boolean {
        val patternWorks = tab.pattern.isBlank() ||
            PatternMatcher.compile(tab.pattern, tab.mode, playerName = Noisegate.playerName) != null
        return tab.name.isNotBlank() && patternWorks
    }

    override fun save() = onSave(tab)
}

package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.core.FilterEngine
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.MatchMode
import dev.timonso.noisegate.core.MessageScope
import dev.timonso.noisegate.core.PatternMatcher
import dev.timonso.noisegate.core.PatternSet
import dev.timonso.noisegate.core.RuleAction
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

/** Edits one rule and shows right away what it does to a test message. */
class RuleEditorScreen(
    parent: Screen,
    private val rule: FilterRule,
    message: String,
    private val onSave: (FilterRule) -> Unit,
) : EditorScreen(text("editor.rule"), Icon.RULES, parent) {

    constructor(parent: Screen, rule: FilterRule, onSave: (FilterRule) -> Unit) : this(parent, rule, "", onSave)

    private var testMessage = message.replace('\n', ' ')
    private var resultY = 0
    private var result = ""
    private var resultColor = Theme.TEXT_MUTED

    override fun buildForm() {
        addInput(fieldLeft, nextRow("editor.name"), fieldWidth, fieldHeight, text("editor.name"), rule.name) { rule.name = it }
        addPatternRow(rule.pattern, exampleFor(rule.mode), { rule.patterns }, rule::replacePatterns, ::isValidPattern) {
            rule.pattern = it
            updateResult()
        }

        addChoices(nextRow("editor.match"), "mode", MatchMode.entries, rule.mode, ".short") { rule.mode = it }
        addChoices(nextRow("editor.messages"), "scope", MessageScope.entries, rule.scope, ".short") { rule.scope = it }
        addActions(nextRow("editor.action"))
        when (rule.action) {
            RuleAction.REPLACE -> addInput(
                fieldLeft, nextRow("editor.replacement"), fieldWidth, fieldHeight, text("editor.replacement"), rule.replacement,
            ) {
                rule.replacement = it
                updateResult()
            }
            RuleAction.HIGHLIGHT -> addColorRow({ rule.color }) { rule.color = it }
            else -> {}
        }

        val switches = nextRow("editor.options")
        addSwitch(switches, 0, 3, "editor.ignore_case", Icon.CASE, rule.ignoreCase) { rule.ignoreCase = it }
        addSwitch(switches, 1, 3, "editor.evasion", Icon.MASK, rule.catchEvasion) { rule.catchEvasion = it }
            .active = rule.mode != MatchMode.REGEX
        addSwitch(switches, 2, 3, "editor.sound", Icon.SOUND, rule.sound) { rule.sound = it }

        val test = nextRow("editor.test")
        addInput(fieldLeft, test, fieldWidth, fieldHeight, text("editor.test"), testMessage, text("editor.test.hint")) {
            testMessage = it
            updateResult()
        }
        resultY = test + fieldHeight + 3
        updateResult()
    }

    /** One icon for each action and the name of the selected one behind them. */
    private fun addActions(y: Int) {
        RuleAction.entries.forEachIndexed { index, action ->
            val label = text("action.${action.name.lowercase()}")
            val button = FlatButton(fieldLeft + index * 28, y, 26, fieldHeight, label, Icon.of(action), isOn = { rule.action == action }, showLabel = false) {
                rule.action = action
                rebuildWidgets()
            }
            add(button.withTooltip(label))
        }
        val nameLeft = fieldLeft + RuleAction.entries.size * 28 + 4
        drawText(text("action.${rule.action.name.lowercase()}").string, nameLeft, y + (fieldHeight - 8) / 2, maxWidth = right - nameLeft)
    }

    private fun updateResult() {
        updateSaveButton()
        val verdict = FilterEngine(listOf(rule.copy(enabled = true, scope = MessageScope.ALL)), Noisegate.playerName)
            .evaluate(testMessage, fromPlayer = true)

        fun show(text: String, color: Int) {
            result = text
            resultColor = color
        }
        when {
            rule.patterns.isNotEmpty() && !canSave() -> show(text("rules.invalid").string, Theme.DANGER)
            // Without anything to test, the line explains the selected way of matching.
            rule.patterns.isEmpty() || testMessage.isEmpty() ->
                show(text("mode.${rule.mode.name.lowercase()}.info").string, Theme.TEXT_MUTED)
            verdict.hidden -> show(text("editor.result.hidden").string, Theme.ACCENT)
            verdict.edits.isNotEmpty() -> show("→ " + verdict.applyTo(testMessage), Theme.ACCENT)
            else -> show(text("editor.result.unchanged").string, Theme.TEXT_MUTED)
        }
    }

    private fun isValidPattern(pattern: String): Boolean =
        PatternMatcher.compile(pattern, rule.mode, playerName = Noisegate.playerName) != null

    override fun canSave(): Boolean = PatternSet(rule.patterns, rule.mode, playerName = Noisegate.playerName).isValid

    override fun save() {
        rule.replacePatterns(rule.patterns)
        onSave(rule)
    }

    override fun drawAboveWidgets(graphics: GuiGraphicsExtractor) {
        super.drawAboveWidgets(graphics)
        graphics.text(font, font.plainSubstrByWidth(result, fieldWidth), fieldLeft, resultY, resultColor, false)
    }
}

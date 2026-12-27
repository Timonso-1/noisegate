package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FilterEngineTest {

    private fun rule(pattern: String, action: RuleAction, name: String = pattern) =
        FilterRule(name = name, pattern = pattern, action = action)

    private fun engine(vararg rules: FilterRule) = FilterEngine(rules.toList())

    @Test
    fun messageWithoutMatchIsUnchanged() {
        assertEquals(Verdict.UNCHANGED, engine(rule("x", RuleAction.HIDE)).evaluate("hello", true))
    }

    @Test
    fun hideNamesTheRule() {
        val verdict = engine(rule("sale", RuleAction.HIDE, "Ads")).evaluate("Big SALE", false)
        assertTrue(verdict.hidden)
        assertEquals(listOf("Ads"), verdict.matchedRules)
    }

    @Test
    fun censorKeepsTheLength() {
        val text = "that is bad, really bad"
        assertEquals("that is ***, really ***", engine(rule("bad", RuleAction.CENSOR)).evaluate(text, true).applyTo(text))
    }

    @Test
    fun replaceUsesTheCustomText() {
        val replace = rule("noob", RuleAction.REPLACE).copy(replacement = "friend")
        assertEquals("hi friend!", engine(replace).evaluate("hi noob!", true).applyTo("hi noob!"))
    }

    @Test
    fun allowStopsLaterRules() {
        val allow = rule("[Team]", RuleAction.ALLOW)
        val hide = rule("sale", RuleAction.HIDE)
        assertFalse(engine(allow, hide).evaluate("[Team] sale", false).hidden)
        assertTrue(engine(hide, allow).evaluate("[Team] sale", false).hidden)
    }

    @Test
    fun allowKeepsWhatEarlierRulesDid() {
        val verdict = engine(rule("bad", RuleAction.CENSOR), rule("hi", RuleAction.ALLOW)).evaluate("hi bad", true)
        assertEquals("hi ***", verdict.applyTo("hi bad"))
    }

    @Test
    fun firstRuleWinsWhereEditsOverlap() {
        val verdict = engine(rule("bad", RuleAction.CENSOR), rule("bad day", RuleAction.HIGHLIGHT)).evaluate("a bad day", true)
        assertEquals("a *** day", verdict.applyTo("a bad day"))
        assertTrue(verdict.isHighlighted)
    }

    @Test
    fun editsAreSortedByPosition() {
        val verdict = engine(rule("two", RuleAction.CENSOR), rule("one", RuleAction.CENSOR)).evaluate("one two", true)
        assertEquals("*** ***", verdict.applyTo("one two"))
    }

    @Test
    fun scopeAndEnabledAreRespected() {
        val players = rule("hi", RuleAction.HIDE).copy(scope = MessageScope.PLAYERS)
        assertTrue(engine(players).evaluate("hi", true).hidden)
        assertFalse(engine(players).evaluate("hi", false).hidden)
        assertFalse(engine(players.copy(enabled = false)).evaluate("hi", true).hidden)
    }

    @Test
    fun brokenRuleDoesNotAffectOthers() {
        val broken = rule("(", RuleAction.HIDE).copy(mode = MatchMode.REGEX)
        assertTrue(engine(broken, rule("hi", RuleAction.HIDE)).evaluate("hi", true).hidden)
    }

    @Test
    fun defaultRulesWorkOnceEnabled() {
        val engine = FilterEngine(NoisegateConfig.defaultRules().map { it.copy(enabled = true) }, "Timonso")
        assertTrue(engine.evaluate("Steve joined the game", false).hidden)
        assertTrue(engine.evaluate("Steve hat das Spiel verlassen", false).hidden)
        assertTrue(engine.evaluate("<Steve> hey Timonso", true).isHighlighted)
        val link = "<Steve> look https://example.com now"
        assertEquals("<Steve> look ******************* now", engine.evaluate(link, true).applyTo(link))
    }
}

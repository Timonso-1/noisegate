package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PatternSetTest {
    @Test
    fun `one matching pattern is enough`() {
        val rule = FilterRule(pattern = "selling", morePatterns = listOf("buying"), action = RuleAction.HIDE)
        val engine = FilterEngine(listOf(rule))

        assertTrue(engine.evaluate("buying iron", true).hidden)
        assertTrue(engine.evaluate("selling iron", true).hidden)
        assertFalse(engine.evaluate("trading iron", true).hidden)
    }

    @Test
    fun `overlapping matches are censored as one`() {
        val rule = FilterRule(pattern = "noob", morePatterns = listOf("noobs"), action = RuleAction.CENSOR)

        assertEquals("you *****", FilterEngine(listOf(rule)).evaluate("you noobs", true).applyTo("you noobs"))
    }

    @Test
    fun `an invalid pattern does not stop the others`() {
        val set = PatternSet(listOf("(", "gg"), MatchMode.REGEX)

        assertFalse(set.isValid)
        assertTrue(set.matches("gg"))
    }

    @Test
    fun `a window shows what any of its patterns matches`() {
        val filter = TabFilter(ChatTab(morePatterns = listOf("TEAM", "PM")))

        assertTrue(filter.matchesPattern(">> PM | You -> Steve >> hi"))
        assertFalse(filter.matchesPattern("hello"))
    }

    @Test
    fun `hiding a player keeps the messages that only mention them`() {
        val engine = FilterEngine(listOf(FilterRule(pattern = Sender.patternFor("Steve"), mode = MatchMode.REGEX)))
        val written = listOf("<Steve> hi", "Steve: hi", ">> TEAM | DEV Steve >> hi", ">> PM | Steve -> You >> hi")
        val other = listOf("<Alex> hi Steve", ">> TEAM | DEV Alex >> Steve: hi", "[+] DEV Steve", "<Steven> hi")

        written.forEach { assertTrue(engine.evaluate(it, true).hidden, it) }
        other.forEach { assertFalse(engine.evaluate(it, true).hidden, it) }
    }

    @Test
    fun `only players in the sender are offered`() {
        val players = listOf("Steve", "Alex")

        assertEquals(listOf("Alex"), Sender.namedIn(">> TEAM | Alex >> hi Steve", players))
        assertEquals(emptyList(), Sender.namedIn("Steve joined the game", players))
    }
}

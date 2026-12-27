package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PatternMatcherTest {

    private fun matcher(
        pattern: String,
        mode: MatchMode = MatchMode.CONTAINS,
        ignoreCase: Boolean = true,
        evasion: Boolean = false,
        player: String = "",
    ) = assertNotNull(PatternMatcher.compile(pattern, mode, ignoreCase, evasion, player))

    @Test
    fun containsFindsEveryOccurrence() {
        assertEquals(listOf(0..2, 8..10), matcher("bad").find("bad and Bad"))
    }

    @Test
    fun caseCanMatter() {
        assertFalse(matcher("bad", ignoreCase = false).matches("BAD"))
    }

    @Test
    fun wordIgnoresPartsOfLongerWords() {
        val word = matcher("ass", MatchMode.WORD)
        assertFalse(word.matches("first class"))
        assertFalse(word.matches("ass_hat"))
        assertTrue(word.matches("you ass!"))
    }

    @Test
    fun wordHandlesUmlauts() {
        assertFalse(matcher("tür", MatchMode.WORD).matches("Türen"))
        assertTrue(matcher("tür", MatchMode.WORD).matches("Die TÜR!"))
    }

    @Test
    fun startsWithAndExact() {
        assertTrue(matcher("[Shop]", MatchMode.STARTS_WITH).matches("[Shop] Sale"))
        assertFalse(matcher("[Shop]", MatchMode.STARTS_WITH).matches("The [Shop]"))
        assertTrue(matcher("gg", MatchMode.EXACT).matches("GG"))
        assertFalse(matcher("gg", MatchMode.EXACT).matches("gg wp"))
    }

    @Test
    fun specialCharactersAreLiteralOutsideRegex() {
        assertFalse(matcher("a.c").matches("abc"))
        assertTrue(matcher("a.c", MatchMode.REGEX).matches("abc"))
    }

    @Test
    fun unusablePatternsAreRejected() {
        assertNull(PatternMatcher.compile("  ", MatchMode.CONTAINS))
        assertNull(PatternMatcher.compile("(open", MatchMode.REGEX))
        assertNull(PatternMatcher.compile("{player}", MatchMode.WORD))
    }

    @Test
    fun playerPlaceholder() {
        val mention = matcher("{player}", MatchMode.WORD, player = "Timonso")
        assertEquals(listOf(4..10), mention.find("hey timonso!"))
        assertTrue(matcher("^<{player}>", MatchMode.REGEX, player = "Timonso").matches("<Timonso> hi"))
    }

    @Test
    fun evasionIsMappedBackToTheOriginalText() {
        val bad = matcher("bad", evasion = true)
        assertEquals(listOf(4..6), bad.find("so, B4D day"))
        assertEquals(listOf(3..7), bad.find("so b a d"))
        assertEquals(listOf(0..4), bad.find("b.@.d"))
        assertEquals(listOf(0..2), bad.find("bäd"))
    }

    @Test
    fun evasionDoesNotJoinNormalWords() {
        assertFalse(matcher("ass", evasion = true).matches("as strong"))
        assertFalse(matcher("bad", evasion = true).matches("grab a drink"))
    }

    @Test
    fun evasionKeepsPunctuationAtTheEndOfAWord() {
        assertTrue(matcher("hey", MatchMode.WORD, evasion = true).matches("hey! you"))
    }

    @Test
    fun emptyMatchesAreIgnored() {
        assertFalse(matcher("x*", MatchMode.REGEX).matches("abc"))
    }

    @Test
    fun expensiveRegexGivesUpQuickly() {
        val started = System.nanoTime()
        assertFalse(matcher("(a|aa)+$", MatchMode.REGEX).matches("a".repeat(200) + "b"))
        assertTrue((System.nanoTime() - started) / 1_000_000 < 2_000)
    }
}

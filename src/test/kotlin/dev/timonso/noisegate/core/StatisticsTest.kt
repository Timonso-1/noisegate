package dev.timonso.noisegate.core

import dev.timonso.noisegate.config.StatisticsStore
import java.nio.file.Files
import java.time.LocalDate
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StatisticsTest {
    private val monday = LocalDate.of(2026, 12, 28)

    @Test
    fun `a new day starts again but the total keeps counting`() {
        val statistics = Statistics()
        statistics.count(monday) { sent++ }
        statistics.count(monday) { sent++ }
        statistics.count(monday.plusDays(1)) { sent++ }

        assertEquals(1, statistics.today.sent)
        assertEquals(3, statistics.total.sent)
    }

    @Test
    fun `hidden and changed messages are counted per rule`() {
        val engine = FilterEngine(
            listOf(
                FilterRule(name = "", pattern = "noob", action = RuleAction.CENSOR),
                FilterRule(name = "Spam", pattern = "selling", action = RuleAction.HIDE),
            ),
        )
        val counters = Counters()
        counters.countMessage(engine.evaluate("noob", true), mentioned = false)
        counters.countMessage(engine.evaluate("selling dirt", true), mentioned = false)
        counters.countMessage(engine.evaluate("hello", true), mentioned = true)

        assertEquals(3, counters.messages)
        assertEquals(1, counters.hidden)
        assertEquals(1, counters.changed)
        assertEquals(1, counters.mentions)
        assertEquals(mapOf("noob" to 1, "Spam" to 1), counters.rules)
    }

    @Test
    fun `only the text of a message counts as a mention`() {
        val mentions = listOf("<Alex> hi Timonso", "Alex: timonso?", ">> TEAM | DEV Alex >> @Timonso hi", ">> PM | Alex -> You >> Timonso")
        val others = listOf(
            "<Timonso> hello",
            ">> TEAM | DEVELOPMENT Timonso >> test",
            "[+] DEVELOPMENT Timonso",
            "» | Timonso, you are currently, (2026-12-28 01:11:08), on the server",
            "<Alex> hi Timonsoo",
        )
        mentions.forEach { assertTrue(OwnActivity.isMention(it, "Timonso"), it) }
        others.forEach { assertFalse(OwnActivity.isMention(it, "Timonso"), it) }
    }

    @Test
    fun `private messages are recognised by their command`() {
        listOf("msg Alex hi", "tell Alex hi", "w Alex hi there", "r ok", "minecraft:msg Alex hi").forEach {
            assertTrue(OwnActivity.isPrivateMessage(it), it)
        }
        listOf("msg Alex", "r", "home", "warp r", "teammsg hi all").forEach { assertFalse(OwnActivity.isPrivateMessage(it), it) }
    }

    @Test
    fun `the numbers survive saving and loading`() {
        val store = StatisticsStore(Files.createTempDirectory("noisegate").resolve("stats.json"))
        val statistics = Statistics()
        statistics.count(monday) { countShown(listOf("Team"), inMainChat = false, repeated = true) }
        store.save(statistics)

        assertEquals(statistics, store.load())
    }

    @Test
    fun `an unreadable file is kept and counting starts again`() {
        val file = Files.createTempDirectory("noisegate").resolve("stats.json")
        file.writeText("{ nonsense")

        assertEquals(Statistics(), StatisticsStore(file).load())
        assertTrue(file.resolveSibling("stats.json.broken").exists())
    }
}

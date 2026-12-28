package dev.timonso.noisegate.config

import dev.timonso.noisegate.core.ChatSearch
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.NoisegateConfig
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareAndProfilesTest {

    @Test
    fun `a code carries rules and tabs and only adds what is new`() {
        val sender = NoisegateConfig()
        sender.rules.add(FilterRule(name = "Übung", pattern = "gg", morePatterns = listOf("hh")))
        sender.tabs.add(ChatTab(name = "Team", pattern = "TEAM"))
        val shared = ShareCode.decode("  ${ShareCode.encode(sender)}\n")!!

        val receiver = NoisegateConfig()
        assertEquals(ShareCode.Added(1, 1), ShareCode.addTo(receiver, shared))
        assertEquals(sender.rules, receiver.rules)
        assertEquals(ShareCode.Added(0, 0), ShareCode.addTo(receiver, shared))
    }

    @Test
    fun `other text is not a code`() {
        listOf("", "hello", "NG1:", "NG1:hello", "NG1:!!!").forEach { assertNull(ShareCode.decode(it), it) }
    }

    private val folder = Files.createTempDirectory("noisegate")

    private fun profiles() =
        Profiles(folder.resolve("noisegate.json"), folder.resolve("profiles"), folder.resolve("choices.json"))

    @Test
    fun `every server remembers its profile and others get the standard one`() {
        val profiles = profiles()
        assertEquals("CC", profiles.create("CC", NoisegateConfig(timestamps = true)))
        profiles.choose("Play.Example.net:25565", "CC")

        assertEquals("CC", profiles().activeOn("play.example.net"))
        assertEquals(Profiles.STANDARD, profiles.activeOn("other.net"))
        assertEquals(Profiles.STANDARD, profiles.activeOn(null))
        assertTrue(ConfigStore(profiles.fileFor("CC")).load().timestamps)
    }

    @Test
    fun `names are unique and safe for files`() {
        val profiles = profiles()
        profiles.create("CC", NoisegateConfig())
        assertNull(profiles.create("cc", NoisegateConfig()))
        assertNull(profiles.create("standard", NoisegateConfig()))
        assertNull(profiles.create(" .. ", NoisegateConfig()))
        assertNull(profiles.create("con", NoisegateConfig()))
        assertEquals("a_b", profiles.create("a/b", NoisegateConfig()))
        assertEquals(listOf(Profiles.STANDARD, "a_b", "CC"), profiles.names())
    }

    @Test
    fun `renaming keeps the choice and deleting falls back to the standard profile`() {
        val profiles = profiles()
        profiles.create("CC", NoisegateConfig())
        profiles.choose("example.net", "CC")

        assertEquals("Survival", profiles.rename("CC", "Survival"))
        assertEquals("Survival", profiles.activeOn("example.net"))

        profiles.delete("Survival")
        assertEquals(Profiles.STANDARD, profiles.activeOn("example.net"))
        assertEquals(listOf(Profiles.STANDARD), profiles.names())
    }

    @Test
    fun `server files of earlier versions become profiles`() {
        val old = folder.resolve("servers")
        ConfigStore(old.resolve("example.net.json")).save(NoisegateConfig(timestamps = true))
        val profiles = profiles()
        profiles.adopt(old)

        assertEquals("example.net", profiles.activeOn("example.net"))
        assertTrue(ConfigStore(profiles.fileFor("example.net")).load().timestamps)
    }

    @Test
    fun `search finds all words in any order`() {
        assertTrue(ChatSearch.matches("<Steve> selling iron", "IRON steve"))
        assertFalse(ChatSearch.matches("<Steve> selling iron", "gold steve"))
    }

    @Test
    fun aRuleOfTheSameNameTakesThePlaceOfTheOldOne() {
        val config = NoisegateConfig(rules = mutableListOf(FilterRule(name = "Spam", pattern = "a")), tabs = mutableListOf())
        val changed = FilterRule(name = "spam", pattern = "b")
        val other = FilterRule(name = "Links", pattern = "http")

        assertEquals(0, ShareCode.indexToReplace(config, changed))
        assertEquals(-1, ShareCode.indexToReplace(config, other))
        assertEquals(ShareCode.Added(1, 0, 1), ShareCode.addTo(config, ShareCode.Shared(listOf(changed, other))))
        assertEquals(listOf(changed, other), config.rules)
    }

    @Test
    fun onlyTheChosenGroupOfSettingsIsCopied() {
        val from = NoisegateConfig(timestamps = true, longHistory = true)
        val to = NoisegateConfig()

        assertEquals(
            listOf(SettingGroup.TIMESTAMPS, SettingGroup.HISTORY),
            SettingGroup.entries.filter { it.differs(from, to) },
        )
        SettingGroup.TIMESTAMPS.copy(from, to)
        assertEquals(true, to.timestamps)
        assertEquals(false, to.longHistory)
    }
}

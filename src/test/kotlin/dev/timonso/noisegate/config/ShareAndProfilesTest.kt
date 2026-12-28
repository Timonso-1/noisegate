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

    @Test
    fun `a profile comes back after it was switched off`() {
        val profiles = ServerProfiles(Files.createTempDirectory("noisegate"))
        profiles.create("Play.Example.net:25565", NoisegateConfig(timestamps = true))
        assertTrue(profiles.exists("play.example.net"))

        profiles.remove("play.example.net")
        assertFalse(profiles.exists("play.example.net"))

        profiles.create("play.example.net", NoisegateConfig())
        assertTrue(ConfigStore(profiles.fileFor("play.example.net")).load().timestamps)
    }

    @Test
    fun `search finds all words in any order`() {
        assertTrue(ChatSearch.matches("<Steve> selling iron", "IRON steve"))
        assertFalse(ChatSearch.matches("<Steve> selling iron", "gold steve"))
    }
}

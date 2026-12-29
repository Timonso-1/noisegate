package dev.timonso.noisegate.config

import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.Deck
import dev.timonso.noisegate.core.DeckButton
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.MatchMode
import dev.timonso.noisegate.core.NoisegateConfig
import java.nio.file.Files
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConfigStoreTest {

    private val folder = Files.createTempDirectory("noisegate")
    private val file = folder.resolve("noisegate.json")
    private val store = ConfigStore(file)

    @Test
    fun createsDefaults() {
        assertEquals(NoisegateConfig(), store.load())
        assertTrue(file.exists())
    }

    @Test
    fun keepsWhatWasSaved() {
        val config = NoisegateConfig(timestamps = true)
        config.rules.add(FilterRule(name = "Übung", pattern = "<a & b>", mode = MatchMode.WORD))
        store.save(config)
        assertEquals(config, store.load())
    }

    @Test
    fun keepsTheDeck() {
        val config = NoisegateConfig()
        config.deck.enabled = true
        config.deck.buttons.add(DeckButton(name = "GG", icon = "minecraft:diamond", message = "gg"))
        store.save(config)
        assertEquals(config.deck, store.load().deck)
    }

    @Test
    fun missingValuesGetDefaults() {
        file.writeText("""{"rules": [{"name": "x", "pattern": "y"}]}""")
        val config = store.load()
        assertEquals(FilterRule(name = "x", pattern = "y"), config.rules.single())
        assertEquals(NoisegateConfig.defaultTabs(), config.tabs)
        assertEquals(Deck(), config.deck)
    }

    @Test
    fun oldAllTabIsReplacedByTheMainChat() {
        file.writeText("""{"tabs": [{"name": "All"}, {"name": "Team", "pattern": "TEAM"}]}""")
        assertEquals(listOf(ChatTab(name = "Team", pattern = "TEAM")), store.load().tabs)
    }

    @Test
    fun brokenFilesAreKept() {
        for (content in listOf("{ nope", "", """{"rules": [{"mode": "UNKNOWN"}]}""")) {
            file.writeText(content)
            assertEquals(NoisegateConfig(), store.load())
            assertTrue(folder.resolve("noisegate.json.broken").exists())
        }
        assertFalse(folder.resolve("noisegate.json.tmp").exists())
    }
}

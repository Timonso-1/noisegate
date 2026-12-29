package dev.timonso.noisegate

import dev.timonso.noisegate.chat.ChatTabs
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.config.ConfigStore
import dev.timonso.noisegate.config.Profiles
import dev.timonso.noisegate.config.StatisticsStore
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.Counters
import dev.timonso.noisegate.core.FilterEngine
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.NoisegateConfig
import dev.timonso.noisegate.core.Statistics
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.time.LocalDate

/** Holds the current settings and everything that is derived from them. */
object Noisegate {
    const val MOD_ID = "noisegate"
    val LOGGER: Logger = LoggerFactory.getLogger("Noisegate")

    private val configFolder = FabricLoader.getInstance().configDir
    private val profiles = Profiles(
        configFolder.resolve("$MOD_ID.json"),
        configFolder.resolve("$MOD_ID-profiles"),
        configFolder.resolve("$MOD_ID-profiles.json"),
    ).also { it.adopt(configFolder.resolve("$MOD_ID-servers")) }
    private var store = ConfigStore(profiles.fileFor(Profiles.STANDARD))

    /** The address of the server the player is on, or null in singleplayer and in the menus. */
    var server: String? = null
        private set

    /** The name of the profile whose settings are in [config]. */
    var profile = Profiles.STANDARD
        private set

    val profileNames: List<String> get() = profiles.names()

    var config = NoisegateConfig()
        private set
    var engine = FilterEngine(emptyList())
        private set

    private val statisticsStore = StatisticsStore(FabricLoader.getInstance().configDir.resolve("$MOD_ID-stats.json"))
    private var unsavedStatistics = false

    var statistics = Statistics()
        private set

    val playerName: String get() = Minecraft.getInstance().user.name

    /** Reads the file of the profile again and applies it. */
    fun reload() {
        profile = profiles.activeOn(server)
        store = ConfigStore(profiles.fileFor(profile))
        config = store.load()
        rebuild()
    }

    /** Switches to the profile that was last chosen for the server. */
    fun enterServer(address: String?) {
        server = address
        reload()
    }

    /** Chooses a profile for the current server, which remembers it. */
    fun useProfile(name: String) {
        profiles.choose(server, name)
        reload()
    }

    /** The name a new profile would get, or null if [name] cannot be used. */
    fun newProfileName(name: String): String? = profiles.nameFor(name)

    /**
     * Creates a profile with the current settings and the given rules and tabs, and switches to it.
     * False if the name cannot be used.
     */
    fun createProfile(
        name: String,
        rules: List<FilterRule> = config.rules,
        tabs: List<ChatTab> = config.tabs,
    ): Boolean {
        val content = config.copy(rules = rules.toMutableList(), tabs = tabs.toMutableList(), deck = config.deck.duplicate())
        val created = profiles.create(name, content) ?: return false
        useProfile(created)
        return true
    }

    fun renameProfile(name: String, newName: String): Boolean {
        profiles.rename(name, newName) ?: return false
        reload()
        return true
    }

    fun deleteProfile(name: String) {
        profiles.delete(name)
        reload()
    }

    /** The settings of a profile, read from its file. */
    fun contentOf(name: String): NoisegateConfig = ConfigStore(profiles.fileFor(name)).load()

    /** Writes the config without applying it, for changes that already are in effect. */
    fun save() = store.save(config)

    /** Applies the places of the windows without touching the tabs of an open chat. */
    fun rebuildWindows() = ChatWindows.rebuild(config.tabs, config.mainChat, playerName)

    /** Has to be called after every change to [config]. */
    fun saveAndApply() {
        store.save(config)
        rebuild()
    }

    fun loadStatistics() {
        statistics = statisticsStore.load()
    }

    /** Counts something for today and in total. It is written to the file by [saveStatistics]. */
    fun count(change: Counters.() -> Unit) {
        statistics.count(LocalDate.now(), change)
        unsavedStatistics = true
    }

    fun saveStatistics() {
        if (!unsavedStatistics) return
        try {
            statisticsStore.save(statistics)
            unsavedStatistics = false
        } catch (exception: Exception) {
            LOGGER.error("Could not save the statistics", exception)
        }
    }

    fun resetStatistics() {
        statistics = Statistics()
        unsavedStatistics = true
        saveStatistics()
    }

    private fun rebuild() {
        engine = FilterEngine(config.rules, playerName)
        ChatWindows.rebuild(config.tabs, config.mainChat, playerName)
        ChatTabs.rebuild(config.tabs, playerName)
    }

    fun text(key: String, vararg args: Any): MutableComponent = Component.translatable("$MOD_ID.$key", *args)
}

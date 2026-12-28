package dev.timonso.noisegate

import dev.timonso.noisegate.chat.ChatTabs
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.config.ConfigStore
import dev.timonso.noisegate.config.ServerProfiles
import dev.timonso.noisegate.config.StatisticsStore
import dev.timonso.noisegate.core.Counters
import dev.timonso.noisegate.core.FilterEngine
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

    private val globalStore = ConfigStore(FabricLoader.getInstance().configDir.resolve("$MOD_ID.json"))
    private val profiles = ServerProfiles(FabricLoader.getInstance().configDir.resolve("$MOD_ID-servers"))
    private var store = globalStore

    /** The address of the server the player is on, or null in singleplayer and in the menus. */
    var server: String? = null
        private set

    /** Whether this server has settings of its own, which then are the ones in [config]. */
    val hasProfile: Boolean get() = server?.let(profiles::exists) == true

    var config = NoisegateConfig()
        private set
    var engine = FilterEngine(emptyList())
        private set

    private val statisticsStore = StatisticsStore(FabricLoader.getInstance().configDir.resolve("$MOD_ID-stats.json"))
    private var unsavedStatistics = false

    var statistics = Statistics()
        private set

    val playerName: String get() = Minecraft.getInstance().user.name

    /** Reads the config file again and applies it. */
    fun reload() {
        store = server?.takeIf(profiles::exists)?.let { ConfigStore(profiles.fileFor(it)) } ?: globalStore
        config = store.load()
        rebuild()
    }

    /** Switches to the settings that belong to the server, or back to the general ones. */
    fun enterServer(address: String?) {
        server = address
        reload()
    }

    fun useProfile(wanted: Boolean) {
        val address = server ?: return
        if (wanted) profiles.create(address, config) else profiles.remove(address)
        reload()
    }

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

package dev.timonso.noisegate

import dev.timonso.noisegate.chat.ChatTabs
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.config.ConfigStore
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

    private val store = ConfigStore(FabricLoader.getInstance().configDir.resolve("$MOD_ID.json"))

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
        config = store.load()
        rebuild()
    }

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

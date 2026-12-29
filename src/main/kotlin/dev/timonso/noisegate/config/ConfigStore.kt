package dev.timonso.noisegate.config

import com.google.gson.GsonBuilder
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.NoisegateConfig
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

/** Reads and writes the config as a JSON file. */
class ConfigStore(private val file: Path) {

    private val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    /** An unreadable file is kept as "<name>.broken" and replaced with the defaults. */
    fun load(): NoisegateConfig {
        if (!file.exists()) return NoisegateConfig().also(::save)
        return try {
            requireComplete(gson.fromJson(file.readText(), NoisegateConfig::class.java))
        } catch (_: Exception) {
            Files.move(file, file.resolveSibling("${file.fileName}.broken"), StandardCopyOption.REPLACE_EXISTING)
            NoisegateConfig().also(::save)
        }
    }

    fun save(config: NoisegateConfig) {
        Files.createDirectories(file.parent)
        val temporary = file.resolveSibling("${file.fileName}.tmp")
        temporary.writeText(gson.toJson(config))
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
    }

    /**
     * Gson writes null into non-null properties when a value is unknown, such as a misspelled mode.
     * Copying runs Kotlin's null checks, so such a config fails here and not later in the game.
     */
    private fun requireComplete(config: NoisegateConfig): NoisegateConfig = config.copy(
        rules = config.rules.map { it.copy() }.toMutableList(),
        tabs = config.tabs.map { it.duplicate() }.filter { it != OLD_ALL_TAB }.toMutableList(),
        deck = config.deck.duplicate(),
    )

    private companion object {
        /** Was a normal tab at first. Now the main chat always has its own one. */
        val OLD_ALL_TAB = ChatTab(name = "All")
    }
}

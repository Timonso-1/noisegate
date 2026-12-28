package dev.timonso.noisegate.config

import com.google.gson.GsonBuilder
import dev.timonso.noisegate.core.Counters
import dev.timonso.noisegate.core.Statistics
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

/** Reads and writes the statistics as a JSON file. */
class StatisticsStore(private val file: Path) {

    private val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    /** An unreadable file is kept as "<name>.broken" and counting starts again. */
    fun load(): Statistics {
        if (!file.exists()) return Statistics()
        return try {
            val stored = gson.fromJson(file.readText(), Statistics::class.java)
            // Copying runs Kotlin's null checks, the same way as for the config.
            stored.copy(today = stored.today.complete(), total = stored.total.complete())
        } catch (_: Exception) {
            Files.move(file, file.resolveSibling("${file.fileName}.broken"), StandardCopyOption.REPLACE_EXISTING)
            Statistics()
        }
    }

    fun save(statistics: Statistics) {
        Files.createDirectories(file.parent)
        val temporary = file.resolveSibling("${file.fileName}.tmp")
        temporary.writeText(gson.toJson(statistics))
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun Counters.complete(): Counters = copy(rules = rules.toMutableMap(), chats = chats.toMutableMap())
}

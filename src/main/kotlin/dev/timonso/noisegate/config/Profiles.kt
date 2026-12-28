package dev.timonso.noisegate.config

import com.google.gson.Gson
import dev.timonso.noisegate.core.NoisegateConfig
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * Named sets of settings. [STANDARD] is always there and applies wherever no other one was chosen.
 * The choice is remembered for every server.
 *
 * @param standard the file of the standard profile
 * @param folder holds one file for every other profile
 * @param choices remembers which profile was chosen where
 */
class Profiles(private val standard: Path, private val folder: Path, private val choices: Path) {
    private val gson = Gson()
    private val chosen: MutableMap<String, String> = readChoices()

    fun names(): List<String> {
        if (!folder.exists()) return listOf(STANDARD)
        val others = folder.listDirectoryEntries().filter { it.extension == "json" }.map { it.nameWithoutExtension }
        return listOf(STANDARD) + others.sortedBy { it.lowercase() }
    }

    fun fileFor(name: String): Path = if (name == STANDARD) standard else folder.resolve("$name.json")

    /** The profile for a server, or for playing without one if [server] is null. */
    fun activeOn(server: String?): String = chosen[keyFor(server)]?.takeIf { it in names() } ?: STANDARD

    fun choose(server: String?, name: String) {
        if (name == STANDARD) chosen.remove(keyFor(server)) else chosen[keyFor(server)] = name
        saveChoices()
    }

    /** The name a new profile would get, or null if [name] cannot be used. */
    fun nameFor(name: String): String? = cleanName(name)?.takeUnless(::isTaken)

    /** Returns the name under which the profile was created, or null if it cannot be used. */
    fun create(name: String, content: NoisegateConfig): String? {
        val clean = nameFor(name) ?: return null
        ConfigStore(fileFor(clean)).save(content)
        return clean
    }

    fun rename(name: String, newName: String): String? {
        if (name == STANDARD) return null
        val clean = cleanName(newName) ?: return null
        // Only changing capitals is fine, although such a name counts as taken.
        if (!clean.equals(name, ignoreCase = true) && isTaken(clean)) return null
        Files.move(fileFor(name), fileFor(clean))
        chosen.replaceAll { _, value -> if (value == name) clean else value }
        saveChoices()
        return clean
    }

    /** The file is only renamed, so a profile that was deleted by mistake can be brought back. */
    fun delete(name: String) {
        if (name == STANDARD) return
        Files.move(fileFor(name), folder.resolve("$name.json.deleted"), StandardCopyOption.REPLACE_EXISTING)
        chosen.values.removeAll { it == name }
        saveChoices()
    }

    /** Earlier versions had one file for each server in [servers]. Each becomes a profile of its own. */
    fun adopt(servers: Path) {
        if (!servers.exists()) return
        for (file in servers.listDirectoryEntries().filter { it.extension == "json" }) {
            val server = file.nameWithoutExtension
            val name = cleanName(server)?.takeUnless(::isTaken) ?: continue
            Files.createDirectories(folder)
            Files.move(file, fileFor(name))
            choose(server, name)
        }
    }

    private fun isTaken(name: String): Boolean = names().any { it.equals(name, ignoreCase = true) }

    /** Names become file names, so only harmless characters are kept. */
    private fun cleanName(name: String): String? {
        val clean = name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(MAX_NAME).trim(' ', '.')
        return clean.takeUnless { it.isEmpty() || RESERVED.matches(it) }
    }

    /** The same server may be typed with capitals or with the usual port. */
    private fun keyFor(server: String?): String = server.orEmpty().trim().lowercase()
        .removeSuffix(":25565")
        .removeSuffix(".")
        .replace(Regex("[^a-z0-9.-]"), "_")

    private fun readChoices(): MutableMap<String, String> = try {
        val read = if (choices.exists()) gson.fromJson(choices.readText(), Map::class.java) else null
        read.orEmpty().entries.associate { it.key.toString() to it.value.toString() }.toMutableMap()
    } catch (_: Exception) {
        mutableMapOf()
    }

    private fun saveChoices() {
        Files.createDirectories(choices.parent)
        choices.writeText(gson.toJson(chosen))
    }

    companion object {
        const val STANDARD = "Standard"
        const val MAX_NAME = 24

        /** Windows does not allow files with these names. */
        private val RESERVED = Regex("(?i)(con|prn|aux|nul|com\\d|lpt\\d)(\\..*)?")
    }
}

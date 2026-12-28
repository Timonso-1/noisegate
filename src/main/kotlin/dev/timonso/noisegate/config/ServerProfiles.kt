package dev.timonso.noisegate.config

import dev.timonso.noisegate.core.NoisegateConfig
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.exists

/** Settings of their own for single servers, one file each in [folder]. */
class ServerProfiles(private val folder: Path) {

    fun fileFor(address: String): Path = folder.resolve("${nameFor(address)}.json")

    fun exists(address: String): Boolean = fileFor(address).exists()

    /** Gives the server a file of its own: the one it had before, or a copy of [current]. */
    fun create(address: String, current: NoisegateConfig) {
        if (exists(address)) return
        val previous = switchedOff(address)
        if (previous.exists()) Files.move(previous, fileFor(address)) else ConfigStore(fileFor(address)).save(current)
    }

    /** The file is only renamed, so switching the profile on again brings it back. */
    fun remove(address: String) {
        if (exists(address)) Files.move(fileFor(address), switchedOff(address), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun switchedOff(address: String): Path = folder.resolve("${nameFor(address)}.json.off")

    /** The same server may be typed with capitals or with the usual port. */
    private fun nameFor(address: String): String = address.trim().lowercase()
        .removeSuffix(":25565")
        .removeSuffix(".")
        .replace(Regex("[^a-z0-9.-]"), "_")
}

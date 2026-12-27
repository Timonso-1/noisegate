package dev.timonso.noisegate.integration

import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import dev.timonso.noisegate.gui.NoisegateScreen

/** Adds the settings button in Mod Menu. Only loaded if Mod Menu is installed. */
class ModMenuIntegration : ModMenuApi {
    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> =
        ConfigScreenFactory { parent -> NoisegateScreen(parent) }
}

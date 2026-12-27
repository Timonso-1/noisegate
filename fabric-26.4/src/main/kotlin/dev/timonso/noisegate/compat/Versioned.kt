package dev.timonso.noisegate.compat

import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.sounds.SoundEvents
import java.util.Optional

/** Calls that have a different name or signature in Minecraft 26.4. */
object Versioned {

    /** Goes through all parts of a text that share the same style. */
    fun forEachPart(content: Component, action: (Style, String) -> Unit) {
        content.visitUnbounded({ style: Style, text: String ->
            action(style, text)
            Optional.empty<Unit>()
        }, Style.EMPTY)
    }

    fun notificationSound(): SimpleSoundInstance =
        SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EXPERIENCE_ORB_PICKUP), 1.0f, 0.5f)
}

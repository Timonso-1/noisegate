package dev.timonso.noisegate.compat

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.GuiPipeline
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.resources.Identifier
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

    /** Draws something over the game in every frame. */
    fun addHudElement(id: Identifier, draw: (GuiGraphicsExtractor) -> Unit) =
        HudElementRegistry.addLast(id, HudElement { graphics -> draw(graphics) })

    /** Draws a square part of a texture. [u] and [v] are its position in the texture, [color] tints it. */
    fun drawSprite(
        graphics: GuiGraphicsExtractor, texture: Identifier, x: Int, y: Int, u: Int, v: Int, size: Int,
        textureWidth: Int, textureHeight: Int, color: Int,
    ) = graphics.blit(GuiPipeline.TEXTURED, texture, x, y, u.toFloat(), v.toFloat(), size, size, textureWidth, textureHeight, color)
}

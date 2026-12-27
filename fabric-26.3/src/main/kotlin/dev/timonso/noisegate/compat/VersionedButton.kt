package dev.timonso.noisegate.compat

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.network.chat.Component

/** Hides how buttons are drawn in Minecraft 26.3. */
abstract class VersionedButton(x: Int, y: Int, width: Int, height: Int, label: Component, onClick: () -> Unit) :
    Button(x, y, width, height, label, { onClick() }, DEFAULT_NARRATION) {

    protected abstract fun draw(graphics: GuiGraphicsExtractor)

    final override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) = draw(graphics)
}

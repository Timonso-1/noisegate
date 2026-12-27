package dev.timonso.noisegate.compat

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** Hides how screens are drawn in Minecraft 26.4. */
abstract class VersionedScreen(title: Component) : Screen(title) {

    /** False leaves the game behind the screen clearly visible instead of blurring it. */
    protected open val blursGame: Boolean get() = true

    protected abstract fun drawBelowWidgets(graphics: GuiGraphicsExtractor)

    protected open fun drawAboveWidgets(graphics: GuiGraphicsExtractor) {}

    final override fun extractBackground(graphics: GuiGraphicsExtractor) {
        if (blursGame) super.extractBackground(graphics)
    }

    final override fun extractRenderState(graphics: GuiGraphicsExtractor) {
        drawBelowWidgets(graphics)
        super.extractRenderState(graphics)
        drawAboveWidgets(graphics)
    }
}

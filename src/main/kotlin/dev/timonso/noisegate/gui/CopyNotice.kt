package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.compat.VersionedButton
import dev.timonso.noisegate.core.mixColors
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ComponentPath
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.navigation.FocusNavigationEvent
import net.minecraft.network.chat.Component

/** A short "Copied" next to where the player clicked. */
object CopyNotice {
    private const val VISIBLE_MILLIS = 900L
    private const val FADE_MILLIS = 300L
    private const val HEIGHT = 16

    private var copiedAt: Long? = null
    private var x = 0
    private var y = 0

    fun copy(content: String, x: Int, y: Int) {
        Minecraft.getInstance().keyboardHandler.clipboard = content
        copiedAt = System.currentTimeMillis()
        this.x = x
        this.y = y
    }

    fun draw(graphics: GuiGraphicsExtractor, screenWidth: Int) {
        val passed = System.currentTimeMillis() - (copiedAt ?: return)
        val visible = 1f - (passed - VISIBLE_MILLIS).coerceAtLeast(0) / FADE_MILLIS.toFloat()
        // Text that is almost invisible would be drawn solid by the game.
        if (visible < 0.1f) return

        val font = Minecraft.getInstance().font
        val label = text("copied").string
        val width = font.width(label) + Icon.SIZE + 8
        val left = (x - width / 2).coerceIn(2, (screenWidth - width - 2).coerceAtLeast(2))
        val top = (y - HEIGHT - 6).coerceAtLeast(2)
        fun faded(color: Int) = mixColors(Theme.transparent(color), color, visible)
        graphics.fillFramed(left, top, width, HEIGHT, faded(Theme.PRIMARY), faded(Theme.PRIMARY_BORDER))
        Icon.ALLOW.draw(graphics, left + 2, top, faded(Theme.TEXT))
        graphics.text(font, label, left + Icon.SIZE + 3, top + 4, faded(Theme.TEXT), false)
    }
}

/** Shows [CopyNotice] on screens of the game. It has no size and cannot be clicked. */
class CopyNoticeLayer : VersionedButton(0, 0, 0, 0, Component.empty(), {}) {
    init {
        active = false
    }

    override fun draw(graphics: GuiGraphicsExtractor) =
        CopyNotice.draw(graphics, Minecraft.getInstance().window.guiScaledWidth)

    override fun nextFocusPath(event: FocusNavigationEvent): ComponentPath? = null
}

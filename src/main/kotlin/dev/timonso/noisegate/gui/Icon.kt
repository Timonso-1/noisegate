package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.compat.Versioned
import dev.timonso.noisegate.core.RuleAction
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier

/** The icons of the interface. The order has to match tools/make_icons.py, which draws the texture. */
enum class Icon {
    RULES, TABS, LOG, OPTIONS, HIDE, CENSOR, REPLACE, HIGHLIGHT,
    ALLOW, UP, DOWN, EDIT, DELETE, ADD, LINK, COPY,
    MOVE, SOUND, CLOCK, MERGE, WINDOW, CLOSE, TIMER, CASE,
    MASK, LOGO_BUBBLE, LOGO_BARS, COLOR, STATS, SEARCH, LOCK, UNLOCK,
    DECK;

    /** Draws the icon with [SIZE] pixels. Most icons leave a margin of three pixels on each side. */
    fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int, color: Int) = Versioned.drawSprite(
        graphics, TEXTURE, x, y, ordinal % COLUMNS * SIZE, ordinal / COLUMNS * SIZE, SIZE, COLUMNS * SIZE, ROWS * SIZE, color,
    )

    companion object {
        const val SIZE = 16
        private const val COLUMNS = 8
        private const val ROWS = 5
        private val TEXTURE = Identifier.fromNamespaceAndPath(Noisegate.MOD_ID, "textures/gui/icons.png")

        fun of(action: RuleAction): Icon = when (action) {
            RuleAction.HIDE -> HIDE
            RuleAction.CENSOR -> CENSOR
            RuleAction.REPLACE -> REPLACE
            RuleAction.HIGHLIGHT -> HIGHLIGHT
            RuleAction.ALLOW -> ALLOW
        }
    }
}

package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate.text
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/** All items of the game, to choose one as icon. */
class ItemPickerScreen(parent: Screen, private val onPick: (String) -> Unit) : PanelScreen(text("picker.title"), parent) {

    private class Choice(val id: String, val name: String)

    private val all: List<Choice> by lazy {
        BuiltInRegistries.ITEM.stream().toList()
            .map { Choice(BuiltInRegistries.ITEM.getKey(it).toString(), Component.translatable(it.descriptionId).string) }
            .filter { it.id != "minecraft:air" }
    }

    private var query = ""
    private var shown = emptyList<Choice>()
    private var scroll = 0
    private var mouseX = -1.0
    private var mouseY = -1.0

    private val gridTop: Int get() = top + HEADER_HEIGHT + 26
    private val columns: Int get() = (contentWidth / CELL).coerceAtLeast(1)
    private val rows: Int get() = ((bottom - 30 - gridTop) / CELL).coerceAtLeast(1)
    private val maxScroll: Int get() = ((shown.size + columns - 1) / columns - rows).coerceAtLeast(0)

    override fun build() {
        drawHeader(title.string)
        val hint = text("picker.search")
        val search = addInput(left, top + HEADER_HEIGHT + 4, contentWidth, 18, hint, query, hint) {
            query = it
            scroll = 0
            filter()
        }
        setInitialFocus(search)
        filter()
        draw(::drawGrid)
        add(FlatButton(right - 70, bottom - 24, 70, 16, CommonComponents.GUI_CANCEL, onClick = ::onClose))
    }

    private fun filter() {
        val wanted = query.trim()
        shown = all.filter { wanted.isEmpty() || it.name.contains(wanted, true) || it.id.contains(wanted.replace(' ', '_'), true) }
    }

    private fun drawGrid(graphics: GuiGraphicsExtractor) {
        // Without a world there are no items to draw.
        if (DeckView.stackOf("minecraft:paper") == null) {
            graphics.text(font, font.shorten(text("picker.no_world").string, contentWidth), left, gridTop, Theme.TEXT_MUTED, false)
            return
        }
        val hovered = choiceAt(mouseX, mouseY)
        val first = scroll * columns
        for (index in first until minOf(first + rows * columns, shown.size)) {
            val x = left + (index - first) % columns * CELL
            val y = gridTop + (index - first) / columns * CELL
            val choice = shown[index]
            graphics.fillBox(x, y, CELL - 1, CELL - 1, if (choice === hovered) Theme.CARD_HOVER else Theme.CARD)
            DeckView.drawIcon(graphics, choice.id, x + 1, y + 1, Theme.TEXT_MUTED)
        }
    }

    private fun choiceAt(x: Double, y: Double): Choice? {
        if (x < left || x >= left + columns * CELL || y < gridTop || y >= gridTop + rows * CELL) return null
        val column = (x - left).toInt() / CELL
        val row = (y - gridTop).toInt() / CELL
        return shown.getOrNull((scroll + row) * columns + column)
    }

    override fun drawAboveWidgets(graphics: GuiGraphicsExtractor) {
        super.drawAboveWidgets(graphics)
        val choice = choiceAt(mouseX, mouseY) ?: return
        graphics.setTooltipForNextFrame(Component.literal(choice.name), mouseX.toInt(), mouseY.toInt())
    }

    override fun mouseMoved(x: Double, y: Double) {
        mouseX = x
        mouseY = y
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true
        val choice = choiceAt(event.x(), event.y()) ?: return false
        onPick(choice.id)
        onClose()
        return true
    }

    override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        scroll = (scroll - scrollY.toInt()).coerceIn(0, maxScroll)
        return true
    }

    private companion object {
        const val CELL = 19
    }
}

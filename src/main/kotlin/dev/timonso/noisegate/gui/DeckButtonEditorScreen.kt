package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.core.DeckButton
import net.minecraft.client.gui.screens.Screen

/** Edits one button of the deck. */
class DeckButtonEditorScreen(
    parent: Screen,
    private val button: DeckButton,
    private val onSave: (DeckButton) -> Unit,
) : EditorScreen(text("editor.deck"), Icon.DECK, parent) {

    override val iconColor: Int get() = Theme.opaque(button.color)

    override fun buildForm() {
        val name = addInput(fieldLeft, nextRow("editor.name"), fieldWidth, fieldHeight, text("editor.name"), button.name) {
            button.name = it
        }
        name.setMaxLength(DeckButton.MAX_NAME)

        val message = addInput(
            fieldLeft, nextRow("editor.send"), fieldWidth, fieldHeight, text("editor.send"), button.message,
            text("editor.send.example"),
        ) {
            button.message = it
            updateSaveButton()
        }
        message.setMaxLength(DeckButton.MAX_MESSAGE)

        val iconRow = nextRow("editor.icon")
        draw {
            it.fillFramed(fieldLeft, iconRow, fieldHeight, fieldHeight, Theme.FIELD, Theme.BORDER_LIGHT)
            val inset = (fieldHeight - Icon.SIZE) / 2
            DeckView.drawIcon(it, button.icon, fieldLeft + inset, iconRow + inset, iconColor)
        }
        val choose = text("picker.choose")
        val width = FlatButton.widthFor(choose)
        add(
            FlatButton(fieldLeft + fieldHeight + 3, iconRow, width, fieldHeight, choose) {
                minecraft.gui.setScreen(ItemPickerScreen(this) { button.icon = it })
            },
        )
        val idLeft = fieldLeft + fieldHeight + width + 9
        drawText(button.icon.removePrefix("minecraft:"), idLeft, iconRow + (fieldHeight - 8) / 2, Theme.TEXT_MUTED, right - idLeft)

        addColorRow({ button.color }) { button.color = it }
    }

    override fun canSave(): Boolean = button.outgoing() != null

    override fun save() = onSave(button)
}

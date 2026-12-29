package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.DeckHotkeys
import dev.timonso.noisegate.core.DeckButton
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component

/** Edits one button of the deck. */
class DeckButtonEditorScreen(
    parent: Screen,
    private val button: DeckButton,
    /** The place of the button in the deck, null for a new one. */
    private val index: Int?,
    /** Null for a new button. */
    private val onDelete: (() -> Unit)? = null,
    private val onSave: (DeckButton) -> Unit,
) : EditorScreen(text("editor.deck"), Icon.DECK, parent) {

    /** The button as it was, to tell it apart from the others. */
    private val original = button.copy()

    override val iconColor: Int get() = Theme.opaque(button.color)

    /** While true, the next pressed key becomes the key of the button. */
    private var listening = false

    override fun buildForm() {
        val name = addInput(fieldLeft, nextRow("editor.name"), fieldWidth, fieldHeight, text("editor.name"), button.name) {
            button.name = it
            updateSaveButton()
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
        buildKeyRow()
        addDeleteButton()
        drawNameWarning()
    }

    /** Two buttons that look the same could not be told apart. */
    private fun isNameTaken(): Boolean = button.label.isNotBlank() && Noisegate.config.deck.hasLabel(button.label, index)

    /** Next to the title, because the rows of the form are all in use. */
    private fun drawNameWarning() {
        val start = left + 17 + font.width(title) + 8
        draw {
            if (!isNameTaken()) return@draw
            val warning = font.shorten(text("editor.name.taken").string, right - start)
            it.text(font, warning, start, top + 8, Theme.opaque(Theme.DANGER), false)
        }
    }

    private fun addDeleteButton() {
        val delete = onDelete ?: return
        val label = text("action.delete")
        add(
            FlatButton(left, bottom - 24, FlatButton.widthFor(label, hasIcon = true), 16, label, Icon.DELETE, color = Theme.DANGER) {
                delete()
                onClose()
            },
        )
    }

    private fun buildKeyRow() {
        val y = nextRow("editor.key")
        val label = when {
            listening -> text("editor.key.listen")
            button.key.isEmpty() -> text("editor.key.none")
            else -> Component.literal(DeckHotkeys.nameOf(button.key))
        }
        val width = FlatButton.widthFor(label).coerceAtLeast(60)
        add(
            FlatButton(fieldLeft, y, width, fieldHeight, label, isOn = { listening }) {
                listening = !listening
                rebuildWidgets()
            },
        ).withTooltip(text("editor.key.info"))
        if (button.key.isEmpty()) return

        val clear = text("editor.key.clear")
        add(
            FlatButton(
                fieldLeft + width + 3, y, fieldHeight, fieldHeight, clear, Icon.CLOSE,
                color = Theme.DANGER, showLabel = false,
            ) {
                button.key = ""
                listening = false
                rebuildWidgets()
            },
        ).withTooltip(clear)
        drawKeyWarning(y + fieldHeight + 4)
    }

    /** Says what else the chosen key does. */
    private fun drawKeyWarning(y: Int) {
        val other = Noisegate.config.deck.buttonFor(button.key)
        val binding = minecraft.options.keyMappings.firstOrNull { it.saveString() == button.key }
        val warning = when {
            other != null && other != original -> text("editor.key.taken", other.label)
            binding != null -> text("editor.key.used", Component.translatable(binding.name))
            else -> return
        }
        drawText(warning.string, fieldLeft, y, Theme.GOLD, fieldWidth)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (!listening) return super.keyPressed(event)
        // Escape only stops waiting for a key.
        if (event.key() != InputConstants.KEY_ESCAPE) button.key = InputConstants.getKey(event).name
        listening = false
        rebuildWidgets()
        return true
    }

    override fun canSave(): Boolean = button.outgoing() != null && !isNameTaken()

    override fun save() = onSave(button)
}

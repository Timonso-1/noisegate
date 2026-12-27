package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.core.MatchMode
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/** Base for the forms that edit one rule or tab. Changes only count once they are saved. */
abstract class EditorScreen(title: Component, parent: Screen) : PanelScreen(title, parent) {
    private var row = 0

    protected val fieldLeft: Int get() = left + LABEL_WIDTH
    protected val fieldWidth: Int get() = contentWidth - LABEL_WIDTH

    protected abstract fun buildForm()
    protected abstract fun canSave(): Boolean
    protected abstract fun save()

    private var saveButton: FlatButton? = null

    final override fun build() {
        row = 0
        saveButton = add(
            FlatButton(right - 164, bottom - 22, 80, 16, text("editor.save"), { true }) {
                save()
                onClose()
            },
        )
        add(FlatButton(right - 80, bottom - 22, 80, 16, CommonComponents.GUI_CANCEL) { onClose() })
        buildForm()
        updateSaveButton()
    }

    protected fun updateSaveButton() {
        saveButton?.active = canSave()
    }

    /** Starts the next line of the form and returns its y position. */
    protected fun nextRow(labelKey: String): Int {
        val y = top + 26 + row++ * ROW_HEIGHT
        drawText(text(labelKey).string, left, y + 4, Theme.TEXT_MUTED, LABEL_WIDTH - 4)
        return y
    }

    /** A sample pattern, shown in the empty input field. */
    protected fun exampleFor(mode: MatchMode): Component = text("mode.${mode.name.lowercase()}.example")

    /** A button that steps through all [values]. [column] is its place among [columns] in the line. */
    protected fun <E : Enum<E>> addChoice(
        y: Int, column: Int, columns: Int, prefix: String, values: List<E>, current: E, onChange: (E) -> Unit,
    ) {
        val label = text("$prefix.${current.name.lowercase()}")
        addInColumn(y, column, columns, label, { false }) { onChange(values[(current.ordinal + 1) % values.size]) }
            .withTooltip(text("$prefix.${current.name.lowercase()}.info"))
    }

    protected fun addSwitch(y: Int, column: Int, columns: Int, key: String, on: Boolean, onChange: (Boolean) -> Unit): FlatButton =
        addInColumn(y, column, columns, text(key), { on }) { onChange(!on) }.withTooltip(text("$key.info"))

    private fun addInColumn(
        y: Int, column: Int, columns: Int, label: Component, isOn: () -> Boolean, onClick: () -> Unit,
    ): FlatButton {
        val buttonWidth = (fieldWidth - (columns - 1) * 2) / columns
        return add(
            FlatButton(fieldLeft + column * (buttonWidth + 2), y, buttonWidth, 16, label, isOn) {
                onClick()
                rebuildWidgets()
            },
        )
    }

    private companion object {
        const val LABEL_WIDTH = 72
        const val ROW_HEIGHT = 21
    }
}

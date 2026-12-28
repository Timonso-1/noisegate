package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.core.MatchMode
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/** Base for the forms that edit one rule or tab. Changes only count once they are saved. */
abstract class EditorScreen(title: Component, private val icon: Icon, parent: Screen) : PanelScreen(title, parent) {
    private var row = 0

    /** Uses larger controls if the screen has room for them. */
    private val rowHeight: Int get() = if (bottom - top >= 300) 26 else 20
    protected val fieldHeight: Int get() = rowHeight - 4
    protected val fieldLeft: Int get() = left + LABEL_WIDTH
    protected val fieldWidth: Int get() = contentWidth - LABEL_WIDTH

    /**
     * The field for the first pattern and a button that opens the list of all of them.
     * [all] and [replaceAll] read and write the whole list, [onFirst] the first one.
     */
    protected fun addPatternRow(
        first: String, example: Component, all: () -> List<String>, replaceAll: (List<String>) -> Unit,
        isValid: (String) -> Boolean, onFirst: (String) -> Unit,
    ) {
        val patterns = all()
        val several = patterns.size > 1
        // With several patterns the field is only the first one of them, so both say how many there are.
        val rowLabel = if (several) text("editor.pattern.first", patterns.size) else text("editor.pattern")
        val y = nextRow("editor.pattern", rowLabel)
        val label = if (several) text("patterns.count", patterns.size) else text("patterns.add")
        val icon = if (several) Icon.LOG else Icon.ADD
        val listWidth = FlatButton.widthFor(label, hasIcon = true)
        addInput(fieldLeft, y, fieldWidth - listWidth - 3, fieldHeight, text("editor.pattern"), first, example, onFirst)
        val button = FlatButton(right - listWidth, y, listWidth, fieldHeight, label, icon) {
            minecraft.gui.setScreen(PatternListScreen(this, all(), example, isValid, replaceAll))
        }
        val tooltip = if (several) text("patterns.others", patterns.drop(1).joinToString(", ")) else text("patterns.add.info")
        add(button.withTooltip(tooltip))
    }

    protected open val iconColor: Int get() = Theme.ACCENT

    protected abstract fun buildForm()
    protected abstract fun canSave(): Boolean
    protected abstract fun save()

    private var saveButton: FlatButton? = null

    final override fun build() {
        row = 0
        drawHeader()
        draw { icon.draw(it, left - 3, top + 4, iconColor) }
        drawText(title.string, left + 17, top + 8, Theme.GOLD)

        val y = bottom - 24
        add(FlatButton(right - 154, y, 74, 16, CommonComponents.GUI_CANCEL) { onClose() })
        saveButton = add(
            FlatButton(right - 76, y, 76, 16, text("editor.save"), Icon.ALLOW, ButtonStyle.PRIMARY) {
                save()
                onClose()
            },
        )
        buildForm()
        updateSaveButton()
    }

    protected fun updateSaveButton() {
        saveButton?.active = canSave()
    }

    /** Starts the next line of the form and returns its y position. */
    protected fun nextRow(labelKey: String, label: Component = text(labelKey)): Int {
        val y = top + 31 + row++ * rowHeight
        drawText(label.string, left, y + (fieldHeight - 8) / 2, Theme.TEXT_MUTED, LABEL_WIDTH - 4)
        return y
    }

    /** A sample pattern, shown in the empty input field. */
    protected fun exampleFor(mode: MatchMode): Component = text("mode.${mode.name.lowercase()}.example")

    /** A line with one button for each value, so all choices are visible at once. */
    protected fun <E : Enum<E>> addChoices(
        y: Int, prefix: String, values: List<E>, current: E, labelSuffix: String = "", onChange: (E) -> Unit,
    ) = values.forEachIndexed { index, value ->
        val key = "$prefix.${value.name.lowercase()}"
        addInColumn(y, index, values.size, text(key + labelSuffix), null, { value == current }) { onChange(value) }
            .withTooltip(text("$key.info"))
    }

    protected fun addColorRow(current: () -> Int, onPick: (Int) -> Unit) {
        val rightEdge = fieldLeft + colorPickerWidth(fieldHeight).coerceAtMost(fieldWidth)
        addColorPicker(nextRow("editor.color"), fieldHeight, fieldLeft, rightEdge, text("editor.color"), current, onPick)
    }

    protected fun addSwitch(
        y: Int, column: Int, columns: Int, key: String, icon: Icon, on: Boolean, onChange: (Boolean) -> Unit,
    ): FlatButton = addInColumn(y, column, columns, text(key), icon, { on }) { onChange(!on) }.withTooltip(text("$key.info"))

    private fun addInColumn(
        y: Int, column: Int, columns: Int, label: Component, icon: Icon?, isOn: () -> Boolean, onClick: () -> Unit,
    ): FlatButton {
        // Computed from both edges, so the last button always ends at the right edge.
        val start = fieldLeft + column * (fieldWidth + 2) / columns
        val end = fieldLeft + (column + 1) * (fieldWidth + 2) / columns - 2
        return add(
            FlatButton(start, y, end - start, fieldHeight, label, icon, isOn = isOn) {
                onClick()
                rebuildWidgets()
            },
        )
    }

    private companion object {
        const val LABEL_WIDTH = 66
    }
}

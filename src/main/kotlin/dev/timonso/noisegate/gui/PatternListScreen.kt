package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate.text
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/** All patterns of one rule or tab, one in each line. */
class PatternListScreen(
    parent: Screen,
    patterns: List<String>,
    private val example: Component,
    private val isValid: (String) -> Boolean,
    private val onChange: (List<String>) -> Unit,
) : PanelScreen(text("patterns.title"), parent) {

    private val patterns = patterns.toMutableList().apply { if (isEmpty()) add("") }
    private var scroll = 0
    private var maxScroll = 0

    private val listTop: Int get() = top + 38

    override fun build() {
        drawText(title.string, left, top + 10)
        val addLabel = text("patterns.add")
        val addWidth = FlatButton.widthFor(addLabel, hasIcon = true)
        add(
            FlatButton(right - addWidth, top + 10, addWidth, 18, addLabel, Icon.ADD, ButtonStyle.PRIMARY) {
                patterns.add("")
                scroll = patterns.size
                rebuildWidgets()
            },
        )
        drawText(text("patterns.info").string, left, top + 22, Theme.TEXT_MUTED, contentWidth - addWidth - 6)

        val rows = ((bottom - 30 - listTop) / ROW).coerceAtLeast(1)
        maxScroll = (patterns.size - rows).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)
        for (index in scroll until minOf(scroll + rows, patterns.size)) addRow(index, listTop + (index - scroll) * ROW)

        add(FlatButton(right - 70, bottom - 24, 70, 16, CommonComponents.GUI_DONE, onClick = ::onClose))
    }

    private fun addRow(index: Int, y: Int) {
        addInput(left, y, contentWidth - 20, 18, text("editor.pattern"), patterns[index], example) {
            patterns[index] = it
            onChange(patterns)
        }
        // A red line below a pattern that cannot be used.
        draw {
            val pattern = patterns[index]
            if (pattern.isNotBlank() && !isValid(pattern)) it.fill(left, y + 18, left + contentWidth - 20, y + 19, Theme.DANGER)
        }
        val delete = text("action.delete")
        add(
            FlatButton(right - 16, y + 1, 16, 16, delete, Icon.DELETE, ButtonStyle.QUIET, color = Theme.DANGER, showLabel = false) {
                patterns.removeAt(index)
                if (patterns.isEmpty()) patterns.add("")
                onChange(patterns)
                rebuildWidgets()
            },
        ).withTooltip(delete)
    }

    override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        val target = (scroll - scrollY.toInt()).coerceIn(0, maxScroll)
        if (target != scroll) {
            scroll = target
            rebuildWidgets()
        }
        return true
    }

    private companion object {
        const val ROW = 22
    }
}

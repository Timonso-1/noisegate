package dev.timonso.noisegate.gui

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.chat.ChatActions
import dev.timonso.noisegate.core.FilterRule
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ComponentPath
import net.minecraft.client.gui.navigation.FocusNavigationEvent
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.network.chat.Component

/** The menu that a right click on a message of the open chat brings up. */
class MessageMenu(private val screen: ChatScreen) {
    private class Item(val label: Component, val icon: Icon, val action: () -> Unit)

    private var shown = emptyList<Pair<Entry, Item>>()

    /** Returns false if the click was meant for the menu, so nothing else reacts to it. */
    fun allowClick(x: Double, y: Double, button: Int): Boolean {
        if (shown.isNotEmpty()) {
            val chosen = shown.firstOrNull { (entry, _) -> entry.isMouseOver(x, y) }?.second
            close()
            if (chosen != null) {
                chosen.action()
                return false
            }
        }
        if (button != InputConstants.MOUSE_BUTTON_RIGHT) return true
        val message = ChatActions.textAt(x, y) ?: return true
        open(x.toInt(), y.toInt(), message)
        return false
    }

    private fun open(x: Int, y: Int, message: String) {
        val items = buildList {
            add(Item(text("menu.copy"), Icon.COPY) { Minecraft.getInstance().keyboardHandler.clipboard = message })
            add(Item(text("menu.rule"), Icon.RULES) { createRule(message) })
            ChatActions.sendersOf(message).forEach { name ->
                add(Item(text("menu.hide_player", name), Icon.HIDE) { ChatActions.hidePlayer(name) })
            }
        }
        val width = items.maxOf { FlatButton.widthFor(it.label, hasIcon = true) }
        val left = x.coerceAtMost(screen.width - width).coerceAtLeast(0)
        // Above the mouse, because the chat is at the bottom of the screen.
        val top = (y - items.size * HEIGHT).coerceAtLeast(0)

        val widgets = Screens.getWidgets(screen)
        shown = items.mapIndexed { index, item ->
            val entry = Entry(left, top + index * HEIGHT, width, item)
            widgets.add(entry)
            entry to item
        }
    }

    private fun close() {
        val widgets = Screens.getWidgets(screen)
        shown.forEach { (entry, _) -> widgets.remove(entry) }
        shown = emptyList()
    }

    /** Opens the editor with the whole message as the pattern, to be shortened there. */
    private fun createRule(message: String) {
        val line = message.lineSequence().first().take(MAX_PATTERN)
        val draft = FilterRule(pattern = line)
        val editor = RuleEditorScreen(NoisegateScreen(null), draft, message) { saved ->
            Noisegate.config.rules.add(saved)
            Noisegate.saveAndApply()
        }
        Minecraft.getInstance().gui.setScreen(editor)
    }

    /** Never takes the focus, so typing goes on as before. */
    private class Entry(x: Int, y: Int, width: Int, item: Item) :
        FlatButton(x, y, width, HEIGHT, item.label, item.icon, onClick = {}) {
        override fun shouldTakeFocusAfterInteraction(): Boolean = false

        override fun nextFocusPath(event: FocusNavigationEvent): ComponentPath? = null
    }

    private companion object {
        const val HEIGHT = 16
        const val MAX_PATTERN = 500
    }
}

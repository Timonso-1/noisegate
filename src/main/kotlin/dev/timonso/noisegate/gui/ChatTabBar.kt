package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.ChatTabs
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** The row of tabs between the messages and the input field. */
object ChatTabBar {
    private const val HEIGHT = 16
    private const val DISTANCE_TO_BOTTOM = 32

    fun addTo(screen: ChatScreen) {
        if (!Noisegate.config.enabled || !Noisegate.config.showTabs) return

        val widgets = Screens.getWidgets(screen)
        val y = screen.height - DISTANCE_TO_BOTTOM
        var x = 2
        ChatTabs.views.forEachIndexed { index, view ->
            val button = TabButton(x, y, HEIGHT, view, { ChatTabs.selected == index }) { ChatTabs.select(index) }
            widgets.add(button)
            x += button.width + 2
        }
        fun addShortcut(icon: Icon, tooltip: String, target: () -> Screen) {
            val button = ChatButton(x, y, HEIGHT + 4, HEIGHT, Noisegate.text(tooltip), { false }, icon) {
                Minecraft.getInstance().gui.setScreen(target())
            }
            widgets.add(button.withTooltip(Noisegate.text(tooltip)))
            x += button.width + 2
        }
        addShortcut(Icon.MOVE, "layout.title") { LayoutScreen(null) }
        addShortcut(Icon.OPTIONS, "title") { NoisegateScreen(null) }
    }

    /** Never takes the focus, otherwise typing would stop working after a click. */
    private open class ChatButton(
        x: Int, y: Int, width: Int, height: Int, label: Component, isOn: () -> Boolean, icon: Icon? = null,
        onClick: () -> Unit,
    ) : FlatButton(x, y, width, height, label, icon, isOn = isOn, showLabel = icon == null, onClick = onClick) {
        override fun shouldTakeFocusAfterInteraction(): Boolean = false
    }

    private class TabButton(
        x: Int, y: Int, height: Int, private val view: ChatTabs.View, isOn: () -> Boolean, onClick: () -> Unit,
    ) : ChatButton(x, y, widthOf(view), height, Component.literal(view.tab.name), isOn, onClick = onClick) {

        override fun getMessage(): Component =
            Component.literal(if (view.unread > 0) "${view.tab.name} ${unreadText(view)}" else view.tab.name)

        private companion object {
            fun unreadText(view: ChatTabs.View): String = if (view.unread > 99) "99+" else view.unread.toString()

            /** Leaves room for the unread number, so the tabs do not move. */
            fun widthOf(view: ChatTabs.View): Int =
                (Minecraft.getInstance().font.width("${view.tab.name} 99+") + 14).coerceIn(56, 130)
        }
    }
}

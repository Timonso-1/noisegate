package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.ChatTabs
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ComponentPath
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.navigation.FocusNavigationEvent
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** The row of tabs between the messages and the input field. */
object ChatTabBar {
    private const val HEIGHT = 16
    private const val DISTANCE_TO_BOTTOM = 32

    fun addTo(screen: ChatScreen) {
        if (!Noisegate.config.enabled) return

        val widgets = Screens.getWidgets(screen)
        val y = screen.height - DISTANCE_TO_BOTTOM
        // The lock is on the right and also there without tabs.
        widgets.add(LockButton(screen.width - HEIGHT - 6, y, HEIGHT + 4, HEIGHT))
        if (!Noisegate.config.showTabs) return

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
        addShortcut(Icon.SEARCH, "search.title") { SearchScreen(null) }
        addShortcut(Icon.MOVE, "layout.title") { LayoutScreen(null) }
        addShortcut(Icon.OPTIONS, "title") { NoisegateScreen(null) }
    }

    /** Never takes the focus, neither by a click nor by the arrow keys. Otherwise typing and Enter would stop working. */
    private open class ChatButton(
        x: Int, y: Int, width: Int, height: Int, label: Component, isOn: () -> Boolean, icon: Icon? = null,
        onColor: Int = Theme.ACCENT, onClick: () -> Unit,
    ) : FlatButton(x, y, width, height, label, icon, isOn = isOn, showLabel = icon == null, onColor = onColor, onClick = onClick) {
        override fun shouldTakeFocusAfterInteraction(): Boolean = false

        override fun nextFocusPath(event: FocusNavigationEvent): ComponentPath? = null
    }

    /** Locks the windows in place or lets them be moved. */
    private class LockButton(x: Int, y: Int, width: Int, height: Int) : ChatButton(
        x, y, width, height, Noisegate.text("lock"), { Noisegate.config.layoutLocked }, Icon.LOCK,
        onClick = {
            Noisegate.config.layoutLocked = !Noisegate.config.layoutLocked
            Noisegate.save()
        },
    ) {
        override val currentIcon: Icon get() = if (Noisegate.config.layoutLocked) Icon.LOCK else Icon.UNLOCK

        private var shownLocked: Boolean? = null

        init {
            updateTooltip()
        }

        override fun draw(graphics: GuiGraphicsExtractor) {
            updateTooltip()
            super.draw(graphics)
        }

        private fun updateTooltip() {
            val locked = Noisegate.config.layoutLocked
            if (locked == shownLocked) return
            shownLocked = locked
            setTooltip(Tooltip.create(Noisegate.text(if (locked) "lock.on" else "lock.off")))
        }
    }

    private class TabButton(
        x: Int, y: Int, height: Int, private val view: ChatTabs.View, isOn: () -> Boolean, onClick: () -> Unit,
    ) : ChatButton(x, y, widthOf(view), height, Component.literal(view.name), isOn, onColor = Theme.opaque(view.color), onClick = onClick) {

        /** The line in the colour of the tab is there even if the tab is not selected. */
        override fun draw(graphics: GuiGraphicsExtractor) {
            super.draw(graphics)
            graphics.fill(x + 1, y + height - 1, x + width - 1, y + height, Theme.opaque(view.color))
        }

        override fun getMessage(): Component =
            Component.literal(if (view.unread > 0) "${view.name} ${unreadText(view)}" else view.name)

        private companion object {
            fun unreadText(view: ChatTabs.View): String = if (view.unread > 99) "99+" else view.unread.toString()

            /** Leaves room for the unread number, so the tabs do not move. */
            fun widthOf(view: ChatTabs.View): Int =
                (Minecraft.getInstance().font.width("${view.name} 99+") + 14).coerceIn(56, 130)
        }
    }
}

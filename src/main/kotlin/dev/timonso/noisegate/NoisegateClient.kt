package dev.timonso.noisegate

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.Command
import dev.timonso.noisegate.chat.ChatTabs
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.chat.DeckActions
import dev.timonso.noisegate.chat.MessagePipeline
import dev.timonso.noisegate.compat.Versioned
import dev.timonso.noisegate.core.DeckLayout
import dev.timonso.noisegate.gui.ChatTabBar
import dev.timonso.noisegate.gui.ChatWindowDrag
import dev.timonso.noisegate.gui.CopyNoticeLayer
import dev.timonso.noisegate.gui.DeckKey
import dev.timonso.noisegate.gui.DeckScreen
import dev.timonso.noisegate.gui.DeckView
import dev.timonso.noisegate.gui.MessageMenu
import dev.timonso.noisegate.gui.NoisegateScreen
import dev.timonso.noisegate.gui.WheelScreen
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.resources.Identifier

/** Entry point: connects the mod to key mappings, commands and the chat screen. */
object NoisegateClient : ClientModInitializer {
    private const val SCROLLED_LINES = 3
    private const val TICKS_BETWEEN_SAVES = 20 * 60

    private lateinit var deckKey: KeyMapping

    /** The name of the key that opens the deck, as it is set in the controls of the game. */
    fun deckKeyName(): String = deckKey.translatedKeyMessage.string

    override fun onInitializeClient() {
        Noisegate.reload()
        Noisegate.loadStatistics()
        registerStatistics()
        registerKey()
        registerDeck()
        registerCommand()

        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen is ChatScreen) {
                // Comes first, so a click on the deck does not reach anything below it.
                addDeckTo(screen)
                ChatTabBar.addTo(screen)
                Screens.getWidgets(screen).add(CopyNoticeLayer())
                val menu = MessageMenu(screen)
                ScreenMouseEvents.allowMouseClick(screen).register { _, event ->
                    menu.allowClick(event.x(), event.y(), event.button())
                }
                val drag = ChatWindowDrag(screen)
                ScreenMouseEvents.allowMouseClick(screen).register { _, event ->
                    drag.allowClick(event.x(), event.y(), event.button())
                }
                ScreenMouseEvents.allowMouseDrag(screen).register { _, event, _, _ -> drag.allowDrag(event.x(), event.y()) }
                ScreenMouseEvents.allowMouseRelease(screen).register { _, event -> drag.allowRelease(event.x(), event.y()) }
                // Returning false keeps the normal chat from scrolling as well.
                ScreenMouseEvents.allowMouseScroll(screen).register { _, x, y, _, amount ->
                    !ChatWindows.scrollAt(x, y, amount.toInt() * SCROLLED_LINES)
                }
            }
        }
        ClientPlayConnectionEvents.JOIN.register { _, _, client -> Noisegate.enterServer(client.currentServer?.ip) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, client ->
            MessagePipeline.reset()
            ChatTabs.reset()
            client.execute { Noisegate.enterServer(null) }
        }
    }

    /** Messages that arrive are counted by MessagePipeline. This adds the own ones and saves the numbers. */
    private fun registerStatistics() {
        ClientSendMessageEvents.CHAT.register { _ ->
            if (Noisegate.config.enabled) Noisegate.count { sent++ }
        }
        ClientSendMessageEvents.COMMAND.register { command ->
            if (Noisegate.config.enabled) Noisegate.count { countCommand(command) }
        }

        var ticks = 0
        ClientTickEvents.END_CLIENT_TICK.register { _ ->
            if (++ticks % TICKS_BETWEEN_SAVES == 0) Noisegate.saveStatistics()
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, client -> client.execute { Noisegate.saveStatistics() } }
        ClientLifecycleEvents.CLIENT_STOPPING.register { _ -> Noisegate.saveStatistics() }
    }

    private fun registerKey() {
        val category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Noisegate.MOD_ID, "main"))
        deckKey = KeyMappingHelper.registerKeyMapping(
            KeyMapping("key.noisegate.deck", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, category),
        )
        val openSettings = KeyMappingHelper.registerKeyMapping(
            KeyMapping("key.noisegate.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category),
        )
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (openSettings.consumeClick()) client.gui.setScreen(NoisegateScreen(null))
        }
    }

    private fun registerDeck() {
        Versioned.addHudElement(Identifier.fromNamespaceAndPath(Noisegate.MOD_ID, "deck")) { graphics ->
            DeckView.drawOnScreen(graphics, deckKeyName())
        }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (deckKey.consumeClick()) {
                if (Noisegate.config.deck.enabled) {
                    client.gui.setScreen(if (Noisegate.config.deck.wheel) WheelScreen(deckKey) else DeckScreen(deckKey))
                } else {
                    client.gui.hud.setOverlayMessage(Noisegate.text("deck.off"), false)
                }
            }
        }
    }

    /** The deck on the screen can be clicked while the chat is open. */
    private fun addDeckTo(screen: ChatScreen) {
        if (!DeckView.isOnScreen()) return
        val deck = Noisegate.config.deck
        val layout = DeckLayout(deck, screen.width, screen.height)
        deck.buttons.forEachIndexed { index, button ->
            Screens.getWidgets(screen).add(DeckKey(layout.key(index), button) { DeckActions.press(button) })
        }
        ScreenMouseEvents.allowMouseClick(screen).register { _, event ->
            if (!layout.area.contains(event.x(), event.y())) return@register true
            val index = deck.buttons.indices.firstOrNull { layout.key(it).contains(event.x(), event.y()) }
            if (index != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) DeckActions.press(deck.buttons[index])
            false
        }
    }

    private fun registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                ClientCommands.literal(Noisegate.MOD_ID)
                    .executes {
                        // The chat closes itself after a command, so the screen has to open afterwards.
                        val client = Minecraft.getInstance()
                        client.schedule { client.gui.setScreen(NoisegateScreen(null)) }
                        Command.SINGLE_SUCCESS
                    }
                    .then(
                        ClientCommands.literal("toggle").executes { context ->
                            Noisegate.config.enabled = !Noisegate.config.enabled
                            Noisegate.saveAndApply()
                            val state = if (Noisegate.config.enabled) "enabled" else "disabled"
                            context.source.sendFeedback(Noisegate.text("command.$state"))
                            Command.SINGLE_SUCCESS
                        },
                    )
                    .then(
                        ClientCommands.literal("reload").executes { context ->
                            Noisegate.reload()
                            context.source.sendFeedback(Noisegate.text("command.reloaded"))
                            Command.SINGLE_SUCCESS
                        },
                    ),
            )
        }
    }
}

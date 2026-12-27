package dev.timonso.noisegate

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.Command
import dev.timonso.noisegate.chat.ChatTabs
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.chat.MessagePipeline
import dev.timonso.noisegate.gui.ChatTabBar
import dev.timonso.noisegate.gui.NoisegateScreen
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.resources.Identifier

/** Entry point: connects the mod to key mappings, commands and the chat screen. */
object NoisegateClient : ClientModInitializer {
    private const val SCROLLED_LINES = 3

    override fun onInitializeClient() {
        Noisegate.reload()
        registerKey()
        registerCommand()

        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen is ChatScreen) {
                ChatTabBar.addTo(screen)
                // Returning false keeps the normal chat from scrolling as well.
                ScreenMouseEvents.allowMouseScroll(screen).register { _, x, y, _, amount ->
                    !ChatWindows.scrollAt(x, y, amount.toInt() * SCROLLED_LINES)
                }
            }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            MessagePipeline.reset()
            ChatTabs.reset()
        }
    }

    private fun registerKey() {
        val category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Noisegate.MOD_ID, "main"))
        val openSettings = KeyMappingHelper.registerKeyMapping(
            KeyMapping("key.noisegate.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category),
        )
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (openSettings.consumeClick()) client.gui.setScreen(NoisegateScreen(null))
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

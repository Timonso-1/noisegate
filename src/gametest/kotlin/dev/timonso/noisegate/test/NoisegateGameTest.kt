package dev.timonso.noisegate.test

import com.mojang.blaze3d.platform.InputConstants
import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.chat.ChatActions
import dev.timonso.noisegate.chat.ChatHistory
import dev.timonso.noisegate.chat.ChatTabs
import dev.timonso.noisegate.chat.ChatWindows
import dev.timonso.noisegate.chat.ComponentEditor
import dev.timonso.noisegate.chat.FilterLog
import dev.timonso.noisegate.chat.FilterableChat
import dev.timonso.noisegate.chat.MessageInfo
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.gui.ItemPickerScreen
import dev.timonso.noisegate.gui.DeckScreen
import dev.timonso.noisegate.gui.DeckButtonEditorScreen
import dev.timonso.noisegate.core.DeckLayout
import dev.timonso.noisegate.core.DeckButton
import dev.timonso.noisegate.core.Deck
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.MatchMode
import dev.timonso.noisegate.core.NoisegateConfig
import dev.timonso.noisegate.core.RuleAction
import dev.timonso.noisegate.core.WindowPlacement
import dev.timonso.noisegate.gui.LayoutScreen
import dev.timonso.noisegate.gui.NoisegateScreen
import dev.timonso.noisegate.gui.SearchScreen
import dev.timonso.noisegate.gui.ShareScreen
import dev.timonso.noisegate.config.ShareCode
import dev.timonso.noisegate.gui.PatternListScreen
import dev.timonso.noisegate.gui.ProfilesScreen
import dev.timonso.noisegate.gui.RuleEditorScreen
import dev.timonso.noisegate.gui.TabEditorScreen
import dev.timonso.noisegate.gui.WheelScreen
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FontDescription
import net.minecraft.network.chat.contents.objects.PlayerSprite
import net.minecraft.world.item.component.ResolvableProfile

/** Runs the mod in the real game and takes screenshots of the chat and all screens. */
@Suppress("UnstableApiUsage")
class NoisegateGameTest : FabricClientGameTest {

    override fun runTest(context: ClientGameTestContext) {
        context.input.resizeWindow(1280, 720)
        // Has to come before anything saves the config, because that creates the tabs again.
        checkEquals("Chat", context.fromClient { ChatTabs.views.first().name })
        context.worldBuilder().create().use { world ->
            world.connection.waitForChunksRender()
            context.onClient { setUp(it) }
            context.onClient { sendMessages(it) }
            context.onClient { checkMessages() }
            checkChatScreen(context)
            checkSettings(context)
            checkShortcuts(context)
            checkSentMessages(context)
            checkWindows(context)
            checkTimestamps(context)
            checkPlayerHeads(context)
            checkMessageMenu(context)
            checkLongHistory(context)
            checkDragAndScreens(context)
            checkExclusiveTab(context)
            checkDeck(context)
            checkWindowTabs(context)
        }
    }

    private fun checkExclusiveTab(context: ClientGameTestContext) {
        context.onClient { client ->
            Noisegate.config.enabled = true
            Noisegate.config.showTabs = true
            Noisegate.config.tabs.clear()
            Noisegate.config.tabs += ChatTab(name = "Events", pattern = "was slain", onlyInThisTab = true)
            Noisegate.saveAndApply()
            ChatTabs.reset()

            client.gui.hud.chat.addServerSystemMessage(Component.literal("Zoe was slain by Creeper"))
            val death = ChatHistory.messages.last().content
            checkEquals(false, ChatTabs.shows(death))
            checkEquals(0, ChatTabs.views[0].unread)
            checkEquals(1, ChatTabs.views[1].unread)
            ChatTabs.select(1)
            checkEquals(true, ChatTabs.shows(death))
            ChatTabs.select(0)
        }
    }

    private fun checkDeck(context: ClientGameTestContext) {
        context.onClient {
            Noisegate.config.tabs.clear()
            Noisegate.config.deck = Deck(
                enabled = true,
                onScreen = true,
                buttons = mutableListOf(
                    DeckButton("GG", "minecraft:diamond", "gg", 0x4ADE80),
                    DeckButton("Spawn", "minecraft:compass", "/spawn"),
                    DeckButton("Hi", "minecraft:cake", "hi all", 0xF472B6),
                    DeckButton("AFK", "minecraft:clock", "afk", 0xFACC15),
                    DeckButton("Trade", "minecraft:emerald", "selling diamonds", 0x2DD4BF, "key.keyboard.j"),
                ),
            )
            Noisegate.saveAndApply()
        }
        context.waitTicks(5)
        context.takeScreenshot("deck-hud")

        context.input.pressKey(InputConstants.KEY_B)
        context.waitForScreen(DeckScreen::class.java)
        context.waitTicks(2)
        capture(context, "deck")
        context.input.pressKey(InputConstants.KEY_1)
        context.waitForScreen(null)
        context.waitTicks(10)
        checkLastMessage(context, "gg")

        // The pause between two messages is measured in real time.
        Thread.sleep(1100)
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(2)
        capture(context, "deck-chat")
        val key = context.fromClient { client ->
            DeckLayout(Noisegate.config.deck, client.gui.screen()!!.width, client.gui.screen()!!.height).key(2)
        }
        clickAt(context, key.x + key.width / 2.0, key.y + key.height / 2.0)
        context.waitTicks(10)
        checkLastMessage(context, "hi all")

        // The own key of a button sends while playing, but not while something is typed into the chat.
        Thread.sleep(1100)
        context.setScreen { null }
        context.waitTick()
        context.input.pressKey(InputConstants.KEY_J)
        context.waitTicks(10)
        checkLastMessage(context, "selling diamonds")
        Thread.sleep(1100)
        val messages = context.fromClient { ChatHistory.messages.size }
        context.setScreen { ChatScreen("", false) }
        context.input.pressKey(InputConstants.KEY_J)
        context.waitTicks(10)
        checkEquals(messages, context.fromClient { ChatHistory.messages.size })

        checkWheel(context)

        context.setScreen { NoisegateScreen(null, NoisegateScreen.Page.DECK) }
        context.waitTicks(2)
        capture(context, "deck-settings")
        context.setScreen { DeckButtonEditorScreen(NoisegateScreen(null), Noisegate.config.deck.buttons[4].copy(), 4) {} }
        context.waitTicks(2)
        capture(context, "deck-editor")
        context.setScreen { ItemPickerScreen(NoisegateScreen(null)) {} }
        context.waitTicks(2)
        capture(context, "deck-icons")
        context.setScreen { null }
    }

    /** Holding the key shows the wheel, letting go sends what the mouse points at. */
    private fun checkWheel(context: ClientGameTestContext) {
        Thread.sleep(1100)
        context.setScreen { null }
        context.onClient {
            Noisegate.config.deck.wheel = true
            Noisegate.saveAndApply()
        }
        context.input.holdKey(InputConstants.KEY_B)
        context.waitForScreen(WheelScreen::class.java)
        context.waitTicks(2)
        val (x, y) = context.fromClient { client ->
            val screen = client.gui.screen()!!
            // The third part is the one to the right.
            (screen.width / 2 + 55.0) to (screen.height / 2.0)
        }
        val scale = context.fromClient { it.window.guiScale.toDouble() }
        context.input.setCursorPos(x * scale, y * scale)
        context.waitTicks(30)
        // Held for longer than it takes until the key repeats, the wheel stays.
        context.waitForScreen(WheelScreen::class.java)
        context.takeScreenshot("deck-wheel")
        context.input.releaseKey(InputConstants.KEY_B)
        context.waitForScreen(null)
        context.waitTicks(10)
        checkLastMessage(context, "hi all")

        context.setScreen { NoisegateScreen(null, NoisegateScreen.Page.DECK) }
        context.waitTicks(2)
        capture(context, "deck-settings-wheel")

        // With toggle, a tap opens the wheel, it stays and another tap closes it without sending.
        context.onClient { Noisegate.config.deck.wheelToggle = true }
        context.setScreen { null }
        context.waitTick()
        val sent = context.fromClient { ChatHistory.messages.size }
        context.input.pressKey(InputConstants.KEY_B)
        context.waitForScreen(WheelScreen::class.java)
        context.waitTicks(10)
        context.waitForScreen(WheelScreen::class.java)
        context.input.pressKey(InputConstants.KEY_B)
        context.waitForScreen(null)
        checkEquals(sent, context.fromClient { ChatHistory.messages.size })

        context.onClient {
            Noisegate.config.deck.wheelToggle = false
            Noisegate.config.deck.wheel = false
            Noisegate.saveAndApply()
        }
    }

    private fun checkLastMessage(context: ClientGameTestContext, end: String) {
        val text = context.fromClient { ChatHistory.messages.last().info.text }
        check(text.endsWith(end)) { "Expected a message ending with <$end> but was <$text>" }
    }

    private fun setUp(client: Minecraft) {
        val examples = NoisegateConfig.defaultRules().onEach { it.enabled = true }
        Noisegate.config.rules.clear()
        Noisegate.config.rules += examples
        Noisegate.config.rules += FilterRule(name = "Insults", pattern = "noob", action = RuleAction.CENSOR, catchEvasion = true)
        Noisegate.config.rules += FilterRule(name = "Broken", pattern = "(", mode = MatchMode.REGEX)
        Noisegate.config.timestamps = true
        Noisegate.saveAndApply()
        client.gui.hud.chat.clearMessages(true)
        FilterLog.clear()
        Noisegate.resetStatistics()
    }

    private fun sendMessages(client: Minecraft) {
        val chat = client.gui.hud.chat
        fun player(name: String, text: String) = chat.addPlayerMessage(Component.literal("<$name> $text"), null, null)

        chat.addServerSystemMessage(Component.literal("Steve joined the game").withStyle(ChatFormatting.YELLOW))
        chat.addServerSystemMessage(Component.literal("[Server] Restart in 10 minutes").withStyle(ChatFormatting.GOLD))
        player("Alex", "does anyone have spare iron?")
        player("Steve", "you n00b, look at https://example.com")
        repeat(3) { player("Alex", "selling diamonds at spawn") }
        player("Alex", "hey ${client.user.name}, are you there?")
    }

    private fun checkMessages() {
        val shown = FilterableChat.current().noisegateMessages().map { it.content().string.substringAfter("] ") }.reversed()
        val expected = listOf(
            "Restart in 10 minutes",
            "<Alex> does anyone have spare iron?",
            "<Steve> you ****, look at *******************",
            "<Alex> selling diamonds at spawn (x3)",
            "<Alex> hey ${Noisegate.playerName}, are you there?",
        )
        checkEquals(expected, shown.map { it.removePrefix("[Server] ") })
        checkEquals(listOf(false, true), FilterLog.entries.map { it.hidden })
        val counted = Noisegate.statistics.today
        checkEquals(listOf(8, 1, 1, 2, 1), listOf(counted.messages, counted.hidden, counted.changed, counted.repeats, counted.mentions))
        checkEquals(1, counted.rules.getValue("Insults"))
    }

    private fun checkChatScreen(context: ClientGameTestContext) {
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(5)
        capture(context, "chat")

        clickButton(context, "Highlights")
        checkEquals(3, context.fromClient { ChatTabs.selected })
        context.input.typeChars("still typing")
        context.waitTick()
        checkEquals("still typing", context.fromClient { client ->
            client.gui.screen()!!.children().filterIsInstance<EditBox>().first().value
        })
        capture(context, "chat-highlights")
        clickButton(context, "Chat")
    }

    private fun checkSettings(context: ClientGameTestContext) {
        context.setScreen { NoisegateScreen(null) }
        context.waitTicks(2)
        capture(context, "rules")
        for (page in listOf("Tabs", "Log", "Statistics", "Options")) {
            clickButton(context, page)
            capture(context, page.lowercase())
        }

        clickButton(context, "by")
        context.waitForScreen(ConfirmLinkScreen::class.java)

        context.setScreen { RuleEditorScreen(NoisegateScreen(null), FilterRule()) {} }
        context.waitTicks(2)
        capture(context, "editor-new")

        context.setScreen {
            RuleEditorScreen(NoisegateScreen(null), Noisegate.config.rules[3].copy(action = RuleAction.HIGHLIGHT)) {}
        }
        context.waitTicks(2)
        context.onClient { client ->
            client.gui.screen()!!.children().filterIsInstance<EditBox>().last().value = "<Steve> you n.0.0.b"
        }
        context.waitTicks(2)
        capture(context, "editor")
        context.setScreen { null }
    }

    private fun checkWindows(context: ClientGameTestContext) {
        val joins = ChatTab(name = "Joins", pattern = "^\\[[+-]]", mode = MatchMode.REGEX, window = WindowPlacement(1.0, 0.3, 160, 10))
        val deaths = ChatTab(name = "Deaths", pattern = "was slain", window = WindowPlacement(1.0, 0.95, 200, 6))
        context.onClient { client ->
            Noisegate.config.tabs += listOf(joins, deaths)
            Noisegate.saveAndApply()

            val chat = client.gui.hud.chat
            for (name in listOf("Steve", "Alex", "Herobrine")) {
                chat.addServerSystemMessage(Component.literal("[+] $name").withStyle(ChatFormatting.GREEN))
            }
            val teleport = Component.literal("Alex was slain by Zombie").withStyle { it.withClickEvent(ClickEvent.SuggestCommand("/tp Alex")) }
            chat.addServerSystemMessage(teleport)
            checkEquals(true, ChatWindows.claims(MessageInfo.of(ChatHistory.messages.last().content)))
            checkEquals(false, ChatTabs.shows(ChatHistory.messages.last().content))
        }
        context.waitTicks(2)
        context.takeScreenshot("windows")

        // A click on the message in the window has to work as it does in the normal chat.
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(2)
        capture(context, "windows-chat")
        val message = context.fromClient { ChatWindows.windows.last().area() }
        // Far enough to the right to miss the timestamp, which is not clickable.
        clickAt(context, message.x + 90.0, message.bottom - 4.0)
        checkEquals("/tp Alex", context.fromClient { client ->
            client.gui.screen()!!.children().filterIsInstance<EditBox>().first().value
        })

        context.setScreen { LayoutScreen(null) }
        context.waitTicks(2)
        val before = context.fromClient { ChatWindows.windows.first().area() }
        val scale = context.fromClient { it.window.guiScale.toDouble() }
        context.input.setCursorPos((before.x + 20) * scale, (before.y + 20) * scale)
        context.waitTick()
        context.input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT)
        context.waitTick()
        context.input.moveCursor(-80 * scale, 30 * scale)
        context.waitTicks(2)
        capture(context, "arrange")
        context.input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT)
        context.waitTicks(2)
        checkEquals(before.copy(x = before.x - 80, y = before.y + 30), context.fromClient { ChatWindows.windows.first().area() })

        checkMainChat(context, scale)

        context.setScreen { TabEditorScreen(NoisegateScreen(null), joins.duplicate()) {} }
        context.waitTicks(2)
        capture(context, "editor-window")
        context.setScreen { null }
    }

    private fun checkMainChat(context: ClientGameTestContext, scale: Double) {
        checkEquals(false, context.fromClient { ChatWindows.replacesMainChat() })
        val original = context.fromClient { client ->
            val screen = client.gui.screen()!!
            ChatWindows.defaultMainPlacement(screen.width, screen.height).areaOn(screen.width, screen.height)
        }
        context.input.setCursorPos((original.x + 10) * scale, (original.y + 10) * scale)
        context.waitTick()
        context.input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT)
        context.waitTick()
        context.input.moveCursor(40 * scale, -10 * scale)
        context.waitTicks(2)
        context.input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT)
        context.waitTicks(2)
        checkEquals(true, context.fromClient { ChatWindows.replacesMainChat() })
        val moved = context.fromClient { client ->
            Noisegate.config.mainChat!!.areaOn(client.gui.screen()!!.width, client.gui.screen()!!.height)
        }
        checkEquals(original.copy(x = original.x + 40, y = original.y - 10), moved)

        // The moved chat has to react to clicks and must not show what belongs to a window.
        context.onClient { client ->
            val warp = Component.literal("Click here to visit the market").withStyle { it.withClickEvent(ClickEvent.SuggestCommand("/warp")) }
            client.gui.hud.chat.addServerSystemMessage(warp)
        }
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(2)
        capture(context, "main-chat-moved")
        clickAt(context, moved.x + 90.0, moved.bottom - 4.0)
        checkEquals("/warp", context.fromClient { client ->
            client.gui.screen()!!.children().filterIsInstance<EditBox>().first().value
        })

        // Hiding a tab removes its window, but the main chat stays.
        context.onClient {
            Noisegate.config.tabs.forEach { it.enabled = false }
            Noisegate.saveAndApply()
            checkEquals(0, ChatWindows.windows.size)
            checkEquals(1, ChatTabs.views.size)
        }
    }

    private fun checkShortcuts(context: ClientGameTestContext) {
        context.input.pressKey(InputConstants.KEY_N)
        context.waitForScreen(NoisegateScreen::class.java)
        context.setScreen { null }

        context.setScreen { ChatScreen("", false) }
        context.input.typeChars("/noisegate")
        context.waitTick()
        context.input.pressKey(InputConstants.KEY_RETURN)
        context.waitForScreen(NoisegateScreen::class.java)
        context.setScreen { null }
    }

    /** The arrow keys pick an older message. They must not move the focus to the tabs, because then Enter presses a tab. */
    private fun checkSentMessages(context: ClientGameTestContext) {
        val before = context.fromClient { Noisegate.statistics.total.sent to Noisegate.statistics.total.mentions }
        for (message in listOf("first message", "second message")) {
            context.setScreen { ChatScreen("", false) }
            context.input.typeChars(message)
            context.waitTick()
            context.input.pressKey(InputConstants.KEY_RETURN)
            context.waitForScreen(null)
        }

        context.setScreen { ChatScreen("", false) }
        context.waitTicks(2)
        repeat(2) {
            context.input.pressKey(InputConstants.KEY_UP)
            context.waitTick()
        }
        context.onClient { client ->
            val input = client.gui.screen()!!.children().filterIsInstance<EditBox>().first()
            checkEquals("first message", input.value)
            check(client.gui.screen()!!.focused === input) { "The input field lost the focus" }
        }
        context.input.pressKey(InputConstants.KEY_RETURN)
        context.waitForScreen(null)

        // Own messages count as sent, not as a mention of the own name.
        context.waitTicks(5)
        checkEquals(
            before.first + 3 to before.second,
            context.fromClient { Noisegate.statistics.total.sent to Noisegate.statistics.total.mentions },
        )
    }

    private fun checkTimestamps(context: ClientGameTestContext) = context.onClient { client ->
        Noisegate.config.timestamps = true
        Noisegate.config.timestampTwelveHours = true
        Noisegate.config.timestampSeconds = true
        Noisegate.config.timestampColor = 0xFACC15
        client.gui.hud.chat.addServerSystemMessage(Component.literal("What time is it?"))
        val shown = FilterableChat.current().noisegateMessages().first().content()
        check(shown.string.matches(Regex("""\[\d{1,2}:\d\d:\d\d [AP]M] What time is it\?"""))) { shown.string }
        checkEquals(0xFACC15, shown.siblings.first().style.color!!.value)
    }

    /** A player head at the start must not keep a pattern from matching and has to survive changes to the text. */
    private fun checkPlayerHeads(context: ClientGameTestContext) = context.onClient { client ->
        val profile = ResolvableProfile.createResolved(client.player!!.gameProfile)
        val message = Component.empty().append(Component.`object`(PlayerSprite(profile, true))).append(">> PM | You -> Steve >> n00b")
        checkEquals(">> PM | You -> Steve >> n00b", ComponentEditor.textOf(message))

        val verdict = Noisegate.engine.evaluate(ComponentEditor.textOf(message), fromPlayer = false)
        val changed = ComponentEditor.apply(message, verdict.edits)
        checkEquals(">> PM | You -> Steve >> ****", ComponentEditor.textOf(changed))
        checkEquals(true, changed.siblings.first().style.font is FontDescription.PlayerSprite)
    }

    /** A right click on the newest message of Minecraft's own chat, and hiding a player. */
    private fun checkMessageMenu(context: ClientGameTestContext) {
        context.onClient { client ->
            Noisegate.config.mainChat = null
            Noisegate.config.tabs.clear()
            Noisegate.saveAndApply()
            client.gui.hud.chat.clearMessages(true)
            client.gui.hud.chat.addPlayerMessage(Component.literal("<Alex> an older message"), null, null)
            client.gui.hud.chat.addServerSystemMessage(Component.literal("copy this line"))
        }
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(3)
        val height = context.fromClient { it.gui.screen()!!.height }
        clickAt(context, 30.0, height - 44.0, InputConstants.MOUSE_BUTTON_RIGHT)
        context.takeScreenshot("menu")
        clickButton(context, "Copy")
        checkEquals("copy this line", context.fromClient { it.keyboardHandler.clipboard })

        context.onClient { client ->
            ChatActions.hidePlayer("Alex")
            checkEquals(1, FilterableChat.current().noisegateMessages().size)
            client.gui.hud.chat.addPlayerMessage(Component.literal("<Alex> a new message"), null, null)
            checkEquals(1, FilterableChat.current().noisegateMessages().size)
        }

        // The title of the moved main chat names the selected tab.
        context.onClient { client ->
            Noisegate.config.mainChat = WindowPlacement(0.0, 0.5, 200, 8)
            Noisegate.config.tabs += ChatTab(name = "Spam", pattern = "spam", morePatterns = listOf("gg"))
            Noisegate.saveAndApply()
            checkEquals("Chat", ChatWindows.mainTitle.orEmpty())
            ChatTabs.select(1)
            checkEquals("Spam", ChatWindows.mainTitle.orEmpty())
        }
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(2)
        context.takeScreenshot("tab-title")

        context.setScreen {
            PatternListScreen(NoisegateScreen(null), listOf("gg", "("), Component.literal("gg"), { it != "(" }) {}
        }
        context.waitTicks(2)
        capture(context, "patterns")
        context.setScreen { null }
    }

    private fun checkLongHistory(context: ClientGameTestContext) {
        context.onClient { client ->
            val chat = client.gui.hud.chat
            fun fill(): Int {
                chat.clearMessages(true)
                repeat(150) { chat.addServerSystemMessage(Component.literal("line number $it")) }
                return FilterableChat.current().noisegateMessages().size
            }
            Noisegate.config.tabs.clear()
            Noisegate.saveAndApply()
            checkEquals(100, fill())

            // The moved main chat can be scrolled all the way back.
            Noisegate.config.longHistory = true
            Noisegate.config.mainChat = WindowPlacement(0.0, 0.5, 200, 8)
            Noisegate.saveAndApply()
            checkEquals(150, fill())

            // A repeated message takes the place of the old one without rebuilding the chat.
            repeat(2) { client.gui.hud.chat.addServerSystemMessage(Component.literal("said twice")) }
            checkEquals(151, FilterableChat.current().noisegateMessages().size)
        }
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(2)
        context.onClient { ChatWindows.scrollMainChat(1000) }
        context.waitTicks(2)
        context.takeScreenshot("long-history")
        context.setScreen { null }
        context.onClient { client ->
            client.gui.hud.chat.clearMessages(true)
            Noisegate.config.longHistory = false
            Noisegate.config.mainChat = null
            Noisegate.saveAndApply()
        }
    }

    /** Grabbing a window in the open chat, the lock, the search and a server profile. */
    private fun checkDragAndScreens(context: ClientGameTestContext) {
        context.onClient {
            Noisegate.config.tabs.clear()
            Noisegate.config.tabs += ChatTab(name = "Spam", pattern = "spam", window = WindowPlacement(0.5, 0.3, 120, 6))
            Noisegate.config.layoutLocked = false
            Noisegate.saveAndApply()
        }
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(3)

        fun window() = context.fromClient { client ->
            Noisegate.config.tabs[0].window!!.areaOn(client.gui.screen()!!.width, client.gui.screen()!!.height)
        }
        fun dragTitle() {
            val title = context.fromClient { ChatWindows.handlesOf(Noisegate.config.tabs[0].window!!, false).title }
            val scale = context.fromClient { it.window.guiScale.toDouble() }
            context.input.setCursorPos((title.x + 10) * scale, (title.y + 5) * scale)
            context.waitTick()
            context.input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT)
            context.waitTick()
            context.input.moveCursor(-40 * scale, 20 * scale)
            context.waitTicks(2)
            context.input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT)
            context.waitTicks(2)
        }

        // Anywhere in the window works, not only the title.
        val start = window()
        val pixels = context.fromClient { it.window.guiScale.toDouble() }
        context.input.setCursorPos((start.x + start.width / 2.0) * pixels, (start.y + start.height / 2.0) * pixels)
        context.waitTick()
        context.input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT)
        context.waitTick()
        context.input.moveCursor(30 * pixels, -10 * pixels)
        context.waitTicks(2)
        context.input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT)
        context.waitTicks(2)
        check(window().x > start.x && window().y < start.y) { "Window was not grabbed inside: $start -> ${window()}" }

        val before = window()
        context.takeScreenshot("unlocked")
        dragTitle()
        val moved = window()
        check(moved.x < before.x && moved.y > before.y) { "Window did not follow the mouse: $before -> $moved" }

        // The lock sits in the bottom right corner.
        val width = context.fromClient { it.gui.screen()!!.width }
        val height = context.fromClient { it.gui.screen()!!.height }
        clickAt(context, width - 12.0, height - 24.0)
        check(context.fromClient { Noisegate.config.layoutLocked }) { "The lock button did not lock" }
        dragTitle()
        checkEquals(moved, window())

        context.setScreen { LayoutScreen(null) }
        context.waitTicks(2)
        context.takeScreenshot("layout")
        context.setScreen { SearchScreen(null) }
        context.waitTicks(2)
        context.takeScreenshot("search")

        // Export with everything chosen, then import the same again: nothing is new.
        context.setScreen { ShareScreen(null) }
        context.waitTicks(2)
        capture(context, "export")
        clickButton(context, "Copy")
        val sharedTabs = context.fromClient { ShareCode.decode(it.keyboardHandler.clipboard)?.tabs?.size ?: 0 }
        checkEquals(1, sharedTabs)
        clickButton(context, "Import")
        context.waitTicks(2)
        capture(context, "import")
        context.setScreen { null }

        context.onClient {
            Noisegate.enterServer("example.org")
            check(Noisegate.createProfile("Test")) { "The profile was not created" }
            Noisegate.config.tabs.clear()
            Noisegate.saveAndApply()
            Noisegate.enterServer(null)
            checkEquals("Standard", Noisegate.profile)
            checkEquals(1, Noisegate.config.tabs.size)
            Noisegate.enterServer("example.org")
            checkEquals("Test", Noisegate.profile)
            checkEquals(0, Noisegate.config.tabs.size)
        }
        context.setScreen { ProfilesScreen(null) }
        context.waitTicks(2)
        capture(context, "profiles")
        clickButton(context, "Take")
        context.waitTicks(2)
        capture(context, "take-over")
        context.setScreen { ShareScreen(null, create = "Chosen") }
        context.waitTicks(2)
        capture(context, "new-profile")
        clickButton(context, "Create")
        context.onClient {
            checkEquals("Chosen", Noisegate.profile)
            Noisegate.deleteProfile("Chosen")
        }
        context.setScreen { null }
        context.onClient {
            Noisegate.deleteProfile("Test")
            checkEquals("Standard", Noisegate.profile)
            Noisegate.enterServer(null)
            Noisegate.config.tabs.clear()
            Noisegate.config.layoutLocked = false
            Noisegate.saveAndApply()
        }
    }

    /** Two windows in one box: choosing a tab, pulling it out and dropping it back. */
    private fun checkWindowTabs(context: ClientGameTestContext) {
        context.onClient {
            Noisegate.config.tabs.clear()
            for (name in listOf("Joins", "Deaths")) {
                Noisegate.config.tabs += ChatTab(name = name, pattern = name, window = WindowPlacement(0.5, 0.3, 160, 6))
            }
            Noisegate.config.layoutLocked = false
            Noisegate.saveAndApply()
        }
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(3)

        fun placement(index: Int) = context.fromClient { Noisegate.config.tabs[index].window!!.copy() }
        fun shared() = placement(0) == placement(1)
        fun title(index: Int) =
            context.fromClient { ChatWindows.handlesOf(Noisegate.config.tabs[index].window!!, false).title }
        fun drag(fromX: Double, fromY: Double, toX: Double, toY: Double) {
            val scale = context.fromClient { it.window.guiScale.toDouble() }
            context.input.setCursorPos(fromX * scale, fromY * scale)
            context.waitTick()
            context.input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT)
            context.waitTick()
            context.input.moveCursor((toX - fromX) * scale, (toY - fromY) * scale)
            context.waitTicks(2)
            context.input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT)
            context.waitTicks(2)
        }

        check(shared()) { "The windows do not share their place" }
        val bar = title(0)
        val second = context.fromClient { it.font.width("Joins") } + 8 + 1
        val y = bar.y + 5.0
        clickAt(context, bar.x + second + 4.0, y)
        checkEquals("Deaths", context.fromClient { ChatWindows.frontOf(Noisegate.config.tabs) { it.name }.name })
        capture(context, "window-tabs")

        // Pulled down and away, the tab gets its own place.
        drag(bar.x + second + 4.0, y, bar.x + second + 4.0, y + 90.0)
        check(!shared()) { "The tab was not pulled out" }
        context.takeScreenshot("window-tabs-apart")

        // Dropped onto the title of the other window, both share a box again.
        val own = title(1)
        val target = title(0)
        drag(own.x + 6.0, own.y + 5.0, target.x + 40.0, target.y + 5.0)
        check(shared()) { "The window did not join the other one: ${placement(0)} and ${placement(1)}" }

        // On the arrange screen a name is pulled out of the box, here to the side along the titles.
        context.setScreen { LayoutScreen(null) }
        context.waitTicks(2)
        capture(context, "arrange-box")
        val (middleX, middleY) = context.fromClient { client ->
            val screen = client.gui.screen()!!
            val area = Noisegate.config.tabs[0].window!!.areaOn(screen.width, screen.height)
            // The second of two names, just below the middle.
            area.x + area.width / 2.0 to area.y + area.height / 2.0 + 5
        }
        drag(middleX, middleY, middleX + 90.0, middleY)
        check(!shared()) { "The name was not pulled out of the box: ${placement(0)}" }
        context.takeScreenshot("arrange-box-apart")

        // Onto the title of the main chat, which was never moved: the chat gets a tab as well.
        context.setScreen { null }
        context.onClient {
            Noisegate.config.tabs.removeAt(1)
            Noisegate.config.mainChat = null
            Noisegate.saveAndApply()
        }
        context.setScreen { ChatScreen("", false) }
        context.waitTicks(3)
        val window = title(0)
        val chat = context.fromClient { client ->
            val screen = client.window
            val placement = ChatWindows.defaultMainPlacement(screen.guiScaledWidth, screen.guiScaledHeight)
            ChatWindows.handlesOf(placement, true).title
        }
        drag(window.x + 6.0, window.y + 5.0, chat.x + 20.0, chat.y + 5.0)
        check(context.fromClient { Noisegate.config.mainChat == Noisegate.config.tabs[0].window }) {
            "The window did not join the main chat: ${placement(0)}"
        }
        capture(context, "main-chat-tabs")

        // The first tab is the chat again.
        val box = title(0)
        clickAt(context, box.x + 4.0, box.y + 5.0)
        check(context.fromClient { ChatWindows.tabAt(box.x + 4.0, box.y + 5.0)?.first?.key == ChatWindows.MAIN_KEY }) {
            "The main chat has no tab"
        }
        context.takeScreenshot("main-chat-tabs-chat")

        context.setScreen { null }
        context.onClient {
            Noisegate.config.tabs.clear()
            Noisegate.config.mainChat = null
            Noisegate.saveAndApply()
        }
    }

    /** Takes a screenshot and makes sure that no buttons overlap or leave the window. */
    private fun capture(context: ClientGameTestContext, name: String) {
        context.takeScreenshot(name)
        context.onClient { client ->
            val screen = client.gui.screen()!!
            val widgets = screen.children().filterIsInstance<AbstractWidget>()
            check(widgets.isNotEmpty()) { "$name has no widgets" }
            for ((index, first) in widgets.withIndex()) {
                val inside = first.x >= 0 && first.y >= 0 &&
                    first.x + first.width <= screen.width && first.y + first.height <= screen.height
                check(inside) { "$name: '${first.message.string}' is outside of ${screen.width}x${screen.height}" }
                for (second in widgets.drop(index + 1)) {
                    val overlap = first.x < second.x + second.width && second.x < first.x + first.width &&
                        first.y < second.y + second.height && second.y < first.y + first.height
                    check(!overlap) { "$name: '${first.message.string}' overlaps '${second.message.string}'" }
                }
            }
        }
    }

    /** Clicks with the real mouse, so that focus and overlapping widgets are tested as well. */
    private fun clickButton(context: ClientGameTestContext, label: String) {
        val (x, y) = context.fromClient { client ->
            val button = client.gui.screen()!!.children().filterIsInstance<AbstractWidget>()
                .first { it.message.string.substringBefore(" ") == label }
            button.x + button.width / 2.0 to button.y + button.height / 2.0
        }
        clickAt(context, x, y)
    }

    /** Clicks at a position in GUI pixels. */
    private fun clickAt(context: ClientGameTestContext, x: Double, y: Double, button: Int = InputConstants.MOUSE_BUTTON_LEFT) {
        val scale = context.fromClient { it.window.guiScale.toDouble() }
        context.input.setCursorPos(x * scale, y * scale)
        context.waitTick()
        context.input.pressMouse(button)
        context.waitTicks(2)
    }

    private fun ClientGameTestContext.onClient(action: (Minecraft) -> Unit) = runOnClient<RuntimeException> { action(it) }

    private fun <T : Any> ClientGameTestContext.fromClient(action: (Minecraft) -> T): T =
        computeOnClient<T, RuntimeException> { action(it) }

    private fun checkEquals(expected: Any, actual: Any) =
        check(expected == actual) { "Expected <$expected> but was <$actual>" }
}

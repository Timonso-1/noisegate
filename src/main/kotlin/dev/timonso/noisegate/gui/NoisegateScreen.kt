package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.NoisegateClient
import dev.timonso.noisegate.chat.DeckHotkeys
import dev.timonso.noisegate.chat.FilterLog
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.Counters
import dev.timonso.noisegate.core.Deck
import dev.timonso.noisegate.core.DeckButton
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.NoisegateConfig
import dev.timonso.noisegate.core.PatternSet
import dev.timonso.noisegate.core.RuleAction
import dev.timonso.noisegate.core.Timestamp
import dev.timonso.noisegate.core.Wheel
import dev.timonso.noisegate.core.mixColors
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import java.net.URI
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** The main screen with the pages for rules, tabs, the log, the statistics and the options. */
class NoisegateScreen(parent: Screen?, private var page: Page = Page.RULES) : PanelScreen(text("title"), parent) {
    enum class Page(val icon: Icon) {
        RULES(Icon.RULES), TABS(Icon.TABS), DECK(Icon.DECK), LOG(Icon.LOG), STATS(Icon.STATS), OPTIONS(Icon.OPTIONS)
    }

    private var scroll = 0
    private var pageChanged = 0L
    private var selectedTab: HeaderTab? = null
    private var maxScroll = 0
    private var showsToday = true
    private var confirmsReset = false

    private var wheelPreview: WheelView? = null
    private var wheelPage = 0
    private val mouseX: Double get() = minecraft.mouseHandler.getScaledXPos(minecraft.window)
    private val mouseY: Double get() = minecraft.mouseHandler.getScaledYPos(minecraft.window)

    private val config get() = Noisegate.config
    private val listTop: Int get() = top + HEADER_HEIGHT + 24
    private val visibleRows: Int get() = ((bottom - 30 - listTop) / ROW_HEIGHT).coerceAtLeast(1)

    override fun build() {
        buildHeader()
        when (page) {
            Page.RULES -> buildRules()
            Page.TABS -> buildTabs()
            Page.DECK -> buildDeck()
            Page.LOG -> buildLog()
            Page.STATS -> buildStats()
            Page.OPTIONS -> buildOptions()
        }
        buildFooter()
    }

    /** The name of the mod, one tab for each page and the switch for the whole filter. */
    private fun buildHeader() {
        drawHeader()
        val switchX = right - ToggleButton.WIDTH
        add(ToggleButton(switchX, top + 6, text("filter"), { config.enabled }) { change { enabled = !enabled } })

        val labels = Page.entries.map { text("page.${it.name.lowercase()}") }
        val widths = labels.map { font.width(it.string) + 10 }
        val needed = widths.sum() + TAB_GAP * (widths.size - 1)
        val filterLabel = text("filter").string
        var end = switchX - 6
        var start = left + font.width(title.string) + 8

        // What does not fit is left out: first the label of the switch, then the name, then the tab labels.
        val showsFilterLabel = start + needed <= end - font.width(filterLabel) - 6
        if (showsFilterLabel) {
            end -= font.width(filterLabel) + 6
            drawText(filterLabel, end + 6, top + 8, Theme.TEXT_MUTED)
        }
        val showsTitle = start + needed <= end
        if (showsTitle) drawText(title.string, left, top + 8, Theme.GOLD) else start = left - 4
        val showsLabels = start + needed <= end

        var x = start
        Page.entries.forEachIndexed { index, target ->
            val width = if (showsLabels) widths[index] else ICON_TAB_WIDTH
            val y = top + HEADER_HEIGHT - HeaderTab.HEIGHT + 1
            val tab = add(
                HeaderTab(x, y, width, labels[index], target.icon, showsLabels, { page == target }) {
                    if (page != target) pageChanged = System.nanoTime()
                    page = target
                    scroll = 0
                    confirmsReset = false
                    rebuildWidgets()
                },
            )
            if (page == target) selectedTab = tab
            x += width + TAB_GAP
        }
    }

    override fun drawAboveWidgets(graphics: GuiGraphicsExtractor) {
        super.drawAboveWidgets(graphics)
        // A new page fades in from the colour of the panel.
        val passed = (System.nanoTime() - pageChanged) / 1_000_000f
        if (passed < FADE_MILLIS) {
            graphics.fill(
                panelLeft + 1, top + HEADER_HEIGHT + 1, panelLeft + panelWidth - 1, bottom - FOOTER_HEIGHT,
                mixColors(Theme.PANEL, Theme.transparent(Theme.PANEL), passed / FADE_MILLIS),
            )
        }
        // The line under the selected tab slides over to the new one.
        val tab = selectedTab ?: return
        val lineX = animations.towards("tabs:x", (tab.x - panelLeft).toFloat(), 60f).toInt() + panelLeft
        val lineWidth = animations.towards("tabs:width", tab.width.toFloat(), 60f).toInt()
        graphics.fill(lineX + 1, top + HEADER_HEIGHT - 1, lineX + lineWidth - 1, top + HEADER_HEIGHT + 1, Theme.GOLD)
    }

    /** The author, the profile in use and the button to close. */
    private fun buildFooter() {
        val y = bottom - 22
        val author = text("author")
        val authorWidth = FlatButton.widthFor(author, hasIcon = true)
        add(
            FlatButton(left - 4, y, authorWidth, 16, author, Icon.LINK, ButtonStyle.QUIET, color = Theme.TEXT_MUTED) {
                ConfirmLinkScreen.confirmLinkNow(this, GITHUB, true)
            },
        )
        val profile = text("profiles.button", Noisegate.profile)
        val profileWidth = FlatButton.widthFor(profile).coerceAtMost(contentWidth - authorWidth - 74)
        add(
            FlatButton(left + authorWidth, y, profileWidth, 16, profile) {
                minecraft.gui.setScreen(ProfilesScreen(this))
            },
        ).withTooltip(text("profiles.title"))
        add(FlatButton(right - 70, y, 70, 16, CommonComponents.GUI_DONE, onClick = ::onClose))
    }

    /** The line below the tabs. */
    private fun describe(key: String, maxWidth: Int) =
        drawText(text(key).string, left, top + HEADER_HEIGHT + 9, Theme.TEXT_MUTED, maxWidth)

    /** Adds a button in the top right corner, [offset] pixels away from the edge. Returns its width. */
    private fun addHeaderButton(label: Component, icon: Icon, style: ButtonStyle, offset: Int = 0, onClick: () -> Unit): Int {
        val buttonWidth = FlatButton.widthFor(label, hasIcon = true)
        add(FlatButton(right - offset - buttonWidth, top + HEADER_HEIGHT + 4, buttonWidth, 17, label, icon, style, onClick = onClick))
        return buttonWidth
    }

    // Rules

    private fun buildRules() {
        val buttonWidth = addHeaderButton(text("rules.add"), Icon.ADD, ButtonStyle.PRIMARY) { editRule(null) }
        describe("page.rules.info", contentWidth - buttonWidth - 6)
        if (config.rules.isEmpty()) drawEmpty(Icon.RULES, "rules.empty")

        forEachVisible(config.rules) { index, rule, y ->
            val valid = isValid(rule)
            val color = when {
                !valid -> Theme.DANGER
                !rule.enabled -> Theme.TEXT_MUTED
                rule.action == RuleAction.HIGHLIGHT -> Theme.opaque(rule.color)
                else -> Theme.ACCENT
            }
            val summary = if (valid) {
                listOf("action.${rule.action.name}", "mode.${rule.mode.name}.short", "scope.${rule.scope.name}")
                    .joinToString(" · ") { text(it.lowercase()).string }
            } else {
                text("rules.invalid").string
            }
            val spaceForButtons = ACTIONS_WIDTH + ToggleButton.WIDTH + 8
            drawRow(y, Icon.of(rule.action), { color }, rule.label, summary, spaceForButtons, shownPatterns(rule.patterns))

            addListActions(config.rules, index, y, right - spaceForButtons) { editRule(index) }
            add(
                ToggleButton(right - ToggleButton.WIDTH - 5, y + 8, Component.literal(rule.name), { rule.enabled }) {
                    change { rule.enabled = !rule.enabled }
                },
            )
        }
    }

    private fun isValid(rule: FilterRule): Boolean =
        PatternSet(rule.patterns, rule.mode, playerName = Noisegate.playerName).isValid

    /** The first pattern and how many more there are. */
    private fun shownPatterns(patterns: List<String>): String {
        val first = patterns.firstOrNull().orEmpty()
        return if (patterns.size > 1) "+${patterns.size - 1}  $first" else first
    }

    private fun editRule(index: Int?) {
        val draft = index?.let { config.rules[it].copy() } ?: FilterRule()
        minecraft.gui.setScreen(RuleEditorScreen(this, draft) { saved -> change { rules.store(index, saved) } })
    }

    // Tabs

    private fun buildTabs() {
        val addWidth = addHeaderButton(text("tabs.add"), Icon.ADD, ButtonStyle.PRIMARY) { editTab(null) }
        val arrangeWidth = addHeaderButton(text("layout.title"), Icon.MOVE, ButtonStyle.NORMAL, addWidth + 4) {
            minecraft.gui.setScreen(LayoutScreen(this))
        }
        describe("page.tabs.info", contentWidth - addWidth - arrangeWidth - 10)

        // The main chat is always the first row and can neither be hidden nor deleted.
        forEachVisible(listOf(null) + config.tabs) { row, tab, y ->
            if (tab == null) {
                val state = text(if (config.mainChat == null) "main_chat.info" else "main_chat.moved").string
                val textWidth = maxOf(font.width(state), font.width(text("main_chat").string))
                drawRow(y, Icon.LOG, { Theme.opaque(config.mainChatColor) }, text("main_chat").string, state, 24 + COLOR_FIELD_WIDTH + 4)
                addColorPicker(y + 6, 16, left + 36 + textWidth, right - 26, text("editor.color"), { config.mainChatColor }) {
                    config.mainChatColor = it
                    Noisegate.saveAndApply()
                }
                addIconButton(right - 21, y + 6, Icon.MOVE, text("layout.title")) { minecraft.gui.setScreen(LayoutScreen(this)) }
            } else {
                buildTabRow(row - 1, tab, y)
            }
        }
    }

    private fun buildTabRow(index: Int, tab: ChatTab, y: Int) {
        val isWindow = tab.window != null
        val summary = buildList {
            add(text(if (isWindow) "tabs.window" else "editor.tab_only").string)
            add(text("scope.${tab.scope.name.lowercase()}").string)
            if (tab.onlyHighlighted) add(text("tabs.only_highlighted").string)
            if (tab.patterns.isNotEmpty() && !showsPatterns) add("\"${shownPatterns(tab.patterns)}\"")
        }
        val spaceForButtons = ACTIONS_WIDTH + ToggleButton.WIDTH + 8
        val icon = if (isWindow) Icon.WINDOW else Icon.TABS
        val color = if (tab.enabled) Theme.opaque(tab.color) else Theme.TEXT_MUTED
        drawRow(y, icon, { color }, tab.name, summary.joinToString(" · "), spaceForButtons, shownPatterns(tab.patterns))

        addListActions(config.tabs, index, y, right - spaceForButtons) { editTab(index) }
        add(
            ToggleButton(right - ToggleButton.WIDTH - 5, y + 8, Component.literal(tab.name), { tab.enabled }) {
                change { tab.enabled = !tab.enabled }
            },
        )
    }

    private fun editTab(index: Int?) {
        val draft = index?.let { config.tabs[it].duplicate() } ?: ChatTab()
        minecraft.gui.setScreen(TabEditorScreen(this, draft) { saved -> change { tabs.store(index, saved) } })
    }

    // Deck

    private fun buildDeck() {
        val deck = config.deck
        var buttonWidth = 0
        if (deck.buttons.size < Deck.MAX_BUTTONS) {
            buttonWidth = addHeaderButton(text("deck.add"), Icon.ADD, ButtonStyle.PRIMARY) { editButton(null) }
        }
        // Switches between the two looks of the deck, here and in the game.
        var taken = buttonWidth
        for (wheel in listOf(true, false)) {
            val label = text(if (wheel) "deck.view_wheel" else "deck.view_grid")
            val width = FlatButton.widthFor(label)
            taken += 4 + width
            add(
                FlatButton(right - taken, top + HEADER_HEIGHT + 4, width, 17, label, isOn = { config.deck.wheel == wheel }) {
                    scroll = 0
                    change { this.deck.wheel = wheel }
                },
            )
        }
        describe("page.deck.info", contentWidth - taken - 6)
        if (deck.wheel) {
            buildWheelPreview()
            return
        }
        wheelPreview = null

        val items = buildList<Item> {
            val key = NoisegateClient.deckKeyName()
            add(
                Option("deck", Icon.DECK, deck.enabled, text("options.deck.info", key)) { y ->
                    addSwitch("deck", y, deck.enabled) { this.deck.enabled = !this.deck.enabled }
                },
            )
            add(switchOption("deck_screen", Icon.WINDOW, deck.onScreen) { this.deck.onScreen = !this.deck.onScreen })
            add(switchOption("deck_keep_open", Icon.LOCK, deck.keepOpen) { this.deck.keepOpen = !this.deck.keepOpen })
            add(columnsOption())
            add(Heading("deck_buttons"))
            deck.buttons.indices.forEach { add(DeckRow(it)) }
        }
        layOut(items)
    }

    /** The switch for the deck and below it the wheel, where a click edits a button or adds one. */
    private fun buildWheelPreview() {
        val deck = config.deck
        val info = text(
            if (deck.wheelToggle) "options.deck.info_toggle" else "options.deck.info_wheel", NoisegateClient.deckKeyName(),
        )
        val modes = listOf(false to text("deck.hold"), true to text("deck.toggle"))
        val reserved = ToggleButton.WIDTH + 12 + modes.sumOf { (_, label) -> FlatButton.widthFor(label) + 3 }
        drawOption(
            Option("deck", Icon.DECK, deck.enabled, info, reserved) { y ->
                addSwitch("deck", y, deck.enabled) { this.deck.enabled = !this.deck.enabled }
                // How the key opens the wheel.
                var x = right - ToggleButton.WIDTH - 10
                for ((toggle, label) in modes.asReversed()) {
                    val width = FlatButton.widthFor(label)
                    x -= width
                    add(
                        FlatButton(x, y + 6, width, 16, label, isOn = { config.deck.wheelToggle == toggle }) {
                            change { this.deck.wheelToggle = toggle }
                        },
                    )
                    x -= 3
                }
            },
            listTop,
        )
        maxScroll = 0
        scroll = 0
        val previewTop = listTop + ROW_HEIGHT
        val space = bottom - FOOTER_HEIGHT - previewTop
        val preview = WheelView(left + contentWidth / 2, previewTop + space / 2, (space / 2 - 1).coerceIn(20, 92))
        wheelPreview = preview
        wheelPage = wheelPage.coerceAtMost(previewPages() - 1)
        draw {
            val shown = config.deck.buttons.drop(wheelPage * Wheel.SLOTS).take(Wheel.SLOTS)
            val footer = if (previewPages() > 1) "${wheelPage + 1}/${previewPages()}" else ""
            preview.draw(it, shown, preview.slotAt(mouseX, mouseY)?.takeIf { _ -> preview.isOnRing(mouseX, mouseY) }, footer, "+")
        }
    }

    /** One more page than in the game if the last one is full, so there is always a free place. */
    private fun previewPages(): Int =
        Wheel.pages((config.deck.buttons.size + 1).coerceAtMost(Deck.MAX_BUTTONS))

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true
        val preview = wheelPreview?.takeIf { page == Page.DECK } ?: return false
        if (!preview.isOnRing(event.x(), event.y())) return false
        val index = wheelPage * Wheel.SLOTS + preview.slotAt(event.x(), event.y())!!
        val size = config.deck.buttons.size
        if (index < size) editButton(index) else if (size < Deck.MAX_BUTTONS) editButton(null)
        return true
    }

    private fun columnsOption() = Option("deck_columns", Icon.TABS) { y ->
        val columns = config.deck.columns
        val next = if (columns >= Deck.COLUMNS.last) Deck.COLUMNS.first else columns + 1
        add(FlatButton(right - 35, y + 6, 30, 16, Component.literal("$columns")) { change { deck.columns = next } })
    }

    private fun drawDeckRow(index: Int, y: Int) {
        val button = config.deck.buttons[index]
        val color = Theme.opaque(button.color)
        val textWidth = contentWidth - 30 - ACTIONS_WIDTH - 8
        draw {
            it.fillFramed(left, y, contentWidth, ROW_HEIGHT - 2, Theme.CARD, Theme.BORDER)
            it.fillBox(left + 4, y + 4, 20, 20, Theme.faint(color))
            DeckView.drawIcon(it, button.icon, left + 6, y + 6, color)
        }
        drawText(button.label, left + 30, y + 5, maxWidth = textWidth)
        val details = if (button.key.isEmpty()) {
            button.message
        } else {
            "${text("deck.key", DeckHotkeys.nameOf(button.key)).string} · ${button.message}"
        }
        drawText(details, left + 30, y + 16, Theme.TEXT_MUTED, textWidth)
        addListActions(config.deck.buttons, index, y, right - ACTIONS_WIDTH - 5) { editButton(index) }
    }

    private fun editButton(index: Int?) {
        val draft = index?.let { config.deck.buttons[it].copy() } ?: DeckButton()
        val delete: (() -> Unit)? = index?.let { { change { deck.buttons.removeAt(it) } } }
        minecraft.gui.setScreen(DeckButtonEditorScreen(this, draft, index, delete) { saved -> change { deck.store(index, saved) } })
    }

    // Log

    private fun buildLog() {
        val entries = FilterLog.entries
        var buttonWidth = 0
        if (entries.isEmpty()) {
            drawEmpty(Icon.LOG, "log.empty")
        } else {
            buttonWidth = addHeaderButton(text("log.clear"), Icon.DELETE, ButtonStyle.NORMAL) {
                FilterLog.clear()
                scroll = 0
                rebuildWidgets()
            }
        }
        describe("page.log.info", contentWidth - buttonWidth - 6)

        forEachVisible(entries) { _, entry, y ->
            val icon = if (entry.hidden) Icon.HIDE else Icon.CENSOR
            val details = "${entry.time.format(CLOCK)} · ${entry.rules.joinToString()}"
            drawRow(y, icon, { if (entry.hidden) Theme.DANGER else Theme.ACCENT }, entry.text.replace('\n', ' '), details, 24)
            addIconButton(right - 21, y + 6, Icon.COPY, text("log.copy")) { CopyNotice.copy(entry.text, right - 13, y + 6) }
                .withTooltip(Component.literal(entry.text))
        }
    }

    // Statistics

    /** A number at the top of the page. */
    private class Figure(val key: String, val icon: Icon, val value: String, val color: Int = Theme.ACCENT)

    /** A line of one of the two lists, with a bar that compares its [count] to the others. */
    private class Bar(val name: String, val count: Int, val color: Int)

    private fun buildStats() {
        val statistics = Noisegate.statistics.apply { startDay(LocalDate.now()) }
        val counters = if (showsToday) statistics.today else statistics.total

        val reset = text(if (confirmsReset) "stats.reset_confirm" else "stats.reset")
        var taken = addHeaderButton(reset, Icon.DELETE, ButtonStyle.NORMAL) {
            if (confirmsReset) Noisegate.resetStatistics()
            confirmsReset = !confirmsReset
            rebuildWidgets()
        }
        for (today in listOf(false, true)) {
            val label = text(if (today) "stats.today" else "stats.total")
            val width = FlatButton.widthFor(label)
            taken += 4 + width
            add(
                FlatButton(right - taken, top + HEADER_HEIGHT + 4, width, 17, label, isOn = { showsToday == today }) {
                    showsToday = today
                    scroll = 0
                    rebuildWidgets()
                },
            )
        }
        describe("page.stats.info", contentWidth - taken - 6)

        val percent = if (counters.messages == 0) 0 else counters.hidden * 100 / counters.messages
        // What the player did has its own block and colour, so it cannot be mistaken for the whole chat.
        val own = listOf(
            Figure("sent", Icon.REPLACE, "${counters.sent}", OWN_COLOR),
            Figure("commands", Icon.OPTIONS, "${counters.commands}", OWN_COLOR),
            Figure("private_sent", Icon.COPY, "${counters.privateSent}", OWN_COLOR),
            Figure("mentions", Icon.SOUND, "${counters.mentions}", OWN_COLOR),
        )
        val chat = listOf(
            Figure("messages", Icon.LOG, "${counters.messages}"),
            Figure("hidden", Icon.HIDE, if (counters.hidden == 0) "0" else "${counters.hidden} ($percent%)", Theme.DANGER),
            Figure("changed", Icon.CENSOR, "${counters.changed}"),
            Figure("highlighted", Icon.HIGHLIGHT, "${counters.highlighted}"),
            Figure("repeats", Icon.MERGE, "${counters.repeats}"),
        )
        val ownTitle = "${text("stats.you").string} · ${Noisegate.playerName}"
        val chatTitle = text("stats.whole_chat").string

        val listsTop = if (contentWidth < COMPACT_BELOW) {
            // Small windows show the two blocks next to each other, with one line per number.
            val width = (contentWidth - 10) / 2
            drawBlockTitle(ownTitle, OWN_COLOR, left, listTop, width)
            drawBlockTitle(chatTitle, Theme.ACCENT, left + width + 10, listTop, width)
            drawLines(own, left, listTop + BLOCK_TITLE_HEIGHT, width)
            drawLines(chat, left + width + 10, listTop + BLOCK_TITLE_HEIGHT, width)
            listTop + BLOCK_TITLE_HEIGHT + chat.size * LINE_STEP + 3
        } else {
            val chatTop = listTop + BLOCK_TITLE_HEIGHT + FIGURE_HEIGHT + 5
            drawBlockTitle(ownTitle, OWN_COLOR, left, listTop, contentWidth)
            drawFigures(listTop + BLOCK_TITLE_HEIGHT, own)
            drawBlockTitle(chatTitle, Theme.ACCENT, left, chatTop, contentWidth)
            drawFigures(chatTop + BLOCK_TITLE_HEIGHT, chat)
            chatTop + BLOCK_TITLE_HEIGHT + FIGURE_HEIGHT + 5
        }
        drawBarLists(listsTop, ruleBars(counters), chatBars(counters))
    }

    private fun drawBlockTitle(title: String, color: Int, x: Int, y: Int, width: Int) {
        drawText(title, x, y, color, width)
        draw { it.fill(x, y + 10, x + width, y + 11, color) }
    }

    private fun drawFigures(y: Int, figures: List<Figure>) {
        val width = (contentWidth - (figures.size - 1) * FIGURE_GAP) / figures.size
        figures.forEachIndexed { index, figure ->
            val x = left + index * (width + FIGURE_GAP)
            draw { it.fillBox(x, y, width, FIGURE_HEIGHT, Theme.CARD) }
            // The icon only fits next to the text if there is enough room.
            val indent = if (width >= 90) 26 else 5
            if (indent > 5) drawTile(figure.icon, x + 3, y + 3) { figure.color }
            drawText(figure.value, x + indent, y + 4, maxWidth = width - indent - 2)
            drawText(text("stats.${figure.key}").string, x + indent, y + 15, Theme.TEXT_MUTED, width - indent - 2)
        }
    }

    private fun drawLines(figures: List<Figure>, x: Int, y: Int, width: Int) {
        figures.forEachIndexed { index, figure ->
            val lineY = y + index * LINE_STEP
            val valueWidth = font.width(figure.value)
            draw { it.fillBox(x, lineY, width, LINE_STEP - 2, Theme.CARD) }
            drawText(text("stats.${figure.key}").string, x + 4, lineY + 2, Theme.TEXT_MUTED, width - valueWidth - 11)
            drawText(figure.value, x + width - valueWidth - 4, lineY + 2, maxWidth = width)
        }
    }

    private fun ruleBars(counters: Counters): List<Bar> = counters.rules.map { (name, count) ->
        val rule = config.rules.firstOrNull { it.label == name }
        val color = when (rule?.action) {
            RuleAction.HIDE -> Theme.DANGER
            RuleAction.HIGHLIGHT -> Theme.opaque(rule.color)
            null -> Theme.TEXT_MUTED
            else -> Theme.ACCENT
        }
        Bar(name, count, color)
    }.sortedByDescending { it.count }

    private fun chatBars(counters: Counters): List<Bar> {
        val others = counters.chats.map { (name, count) ->
            val tab = config.tabs.firstOrNull { it.name == name }
            Bar(name, count, tab?.let { Theme.opaque(it.color) } ?: Theme.TEXT_MUTED)
        }
        val main = Bar(text("main_chat").string, counters.mainChat, Theme.opaque(config.mainChatColor))
        return (others + main).filter { it.count > 0 }.sortedByDescending { it.count }
    }

    /** Two lists next to each other that scroll together. */
    private fun drawBarLists(y: Int, rules: List<Bar>, chats: List<Bar>) {
        val rows = ((bottom - 28 - y - 13) / BAR_HEIGHT).coerceAtLeast(1)
        maxScroll = (maxOf(rules.size, chats.size) - rows).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)

        val width = (contentWidth - 10) / 2
        for ((column, list) in listOf("rules" to rules, "chats" to chats).withIndex()) {
            val (key, bars) = list
            val x = left + column * (width + 10)
            drawText(text("stats.$key").string, x, y, maxWidth = width)
            if (bars.isEmpty()) drawText(text("stats.empty").string, x, y + 14, Theme.TEXT_MUTED, width)

            val highest = bars.maxOfOrNull { it.count } ?: 0
            bars.drop(scroll).take(rows).forEachIndexed { index, bar ->
                val rowY = y + 13 + index * BAR_HEIGHT
                val count = "${bar.count}"
                drawText(bar.name, x, rowY, Theme.TEXT_MUTED, width - font.width(count) - 6)
                drawText(count, x + width - font.width(count), rowY, maxWidth = width)
                val filled = (width.toLong() * bar.count / highest).toInt().coerceAtLeast(2)
                draw {
                    it.fill(x, rowY + 10, x + width, rowY + 12, Theme.CARD)
                    it.fill(x, rowY + 10, x + filled, rowY + 12, bar.color)
                }
            }
        }
    }

    // Options

    /** A line of the page: the heading of a section or a setting. */
    private sealed class Item(val height: Int)

    private class Heading(val key: String) : Item(HEADING_HEIGHT)

    private class DeckRow(val index: Int) : Item(ROW_HEIGHT)

    /** [addControl] gets the y position of the row and adds a switch or something similar in the [reserved] space. */
    private class Option(
        val key: String, val icon: Icon, val isOn: Boolean = true, val info: Component? = null,
        val reserved: Int = 50, val addControl: (y: Int) -> Unit,
    ) : Item(ROW_HEIGHT)

    private fun switchOption(key: String, icon: Icon, isOn: Boolean, toggle: NoisegateConfig.() -> Unit) = Option(key, icon, isOn) { y ->
        addSwitch(key, y, isOn, toggle)
    }

    private fun addSwitch(key: String, y: Int, isOn: Boolean, toggle: NoisegateConfig.() -> Unit) {
        add(ToggleButton(right - ToggleButton.WIDTH - 5, y + 8, text("options.$key"), { isOn }) { change(toggle) })
    }

    private fun buildOptions() {
        describe("page.options.info", contentWidth)
        val items = buildList<Item> {
            add(Heading("chat"))
            add(switchOption("tabs", Icon.TABS, config.showTabs) { showTabs = !showTabs })
            add(switchOption("long_history", Icon.LOG, config.longHistory) { longHistory = !longHistory })
            add(mergeOption())

            add(Heading("time"))
            add(switchOption("timestamps", Icon.CLOCK, config.timestamps) { timestamps = !timestamps })
            if (config.timestamps) {
                add(Option("format", Icon.TIMER, reserved = 130, addControl = ::addTimeFormat))
                add(Option("timestamp_color", Icon.COLOR, addControl = ::addTimestampColor))
            }

            add(Heading("sharing"))
            add(profileOption())
            add(shareOption())
        }
        layOut(items)
    }

    /** Shows the items that fit below each other, from the current scroll position on. */
    private fun layOut(items: List<Item>) {
        val space = bottom - FOOTER_HEIGHT - listTop
        // The furthest it can be scrolled: from there on everything up to the end fits.
        var needed = 0
        var first = items.size
        while (first > 0 && needed + items[first - 1].height <= space) needed += items[--first].height
        maxScroll = first.coerceAtMost(items.lastIndex)
        scroll = scroll.coerceIn(0, maxScroll)

        var y = listTop
        var shown = 0
        for (item in items.drop(scroll)) {
            if (y + item.height > listTop + space) break
            when (item) {
                is Heading -> drawHeading(item, y)
                is Option -> drawOption(item, y)
                is DeckRow -> drawDeckRow(item.index, y)
            }
            y += item.height
            shown++
        }
        if (maxScroll > 0) drawScrollbar(space, shown, items.size)
    }

    private fun drawHeading(heading: Heading, y: Int) {
        val label = text("options.section.${heading.key}").string
        drawText(label, left, y + 3, Theme.GOLD)
        val lineStart = left + font.width(label) + 6
        draw { it.fill(lineStart, y + 6, right, y + 7, Theme.BORDER) }
    }

    private fun drawOption(option: Option, y: Int) {
        // The colour row shows a sample of the time in place of its details.
        val info = if (option.key == "timestamp_color") "" else (option.info ?: text("options.${option.key}.info")).string
        val name = text("options.${option.key}").string
        drawRow(y, option.icon, { if (option.isOn) Theme.ACCENT else Theme.TEXT_MUTED }, name, info, option.reserved)
        option.addControl(y)
    }

    /** Merging and, while it is switched on, the time within which repeats count. */
    private fun mergeOption(): Option {
        val on = config.mergeRepeats
        return Option("merge", Icon.MERGE, on, reserved = 96) { y ->
            addSwitch("merge", y, on) { mergeRepeats = !mergeRepeats }
            if (on) addMergeWindow(y)
        }
    }

    private fun profileOption(): Option {
        val label = text("options.profile.button")
        val width = FlatButton.widthFor(label)
        val info = text("options.profile.info", Noisegate.profile)
        return Option("profile", Icon.LINK, info = info, reserved = width + 12) { y ->
            add(FlatButton(right - width - 5, y + 6, width, 16, label) { minecraft.gui.setScreen(ProfilesScreen(this)) })
        }
    }

    /** Opens the screen for export and import. */
    private fun shareOption() = Option("share", Icon.COPY) { y ->
        val label = text("options.share.button")
        val buttonWidth = FlatButton.widthFor(label)
        add(FlatButton(right - buttonWidth - 5, y + 6, buttonWidth, 16, label) { minecraft.gui.setScreen(ShareScreen(this)) })
    }

    private fun addMergeWindow(y: Int) {
        val next = MERGE_WINDOWS.firstOrNull { it > config.mergeWindowSeconds } ?: MERGE_WINDOWS.first()
        val value = text("options.seconds", config.mergeWindowSeconds)
        add(FlatButton(right - ToggleButton.WIDTH - 51, y + 6, 40, 16, value) { change { mergeWindowSeconds = next } })
            .withTooltip(text("options.merge_window.info"))
    }

    /** 12 or 24 hours, with or without seconds. */
    private fun addTimeFormat(y: Int) {
        val seconds = text("options.timestamp_seconds")
        val secondsWidth = FlatButton.widthFor(seconds)
        add(
            FlatButton(right - secondsWidth - 5, y + 6, secondsWidth, 16, seconds, isOn = { config.timestampSeconds }) {
                change { timestampSeconds = !timestampSeconds }
            },
        )
        val hours = text(if (config.timestampTwelveHours) "options.hours_12" else "options.hours_24")
        val hoursWidth = FlatButton.widthFor(hours)
        add(
            FlatButton(right - secondsWidth - hoursWidth - 8, y + 6, hoursWidth, 16, hours) {
                change { timestampTwelveHours = !timestampTwelveHours }
            },
        )
    }

    /** A sample of the time, some colours to choose from and a field for any other colour. */
    private fun addTimestampColor(y: Int) {
        draw {
            val sample = Timestamp.format(LocalTime.now(), config.timestampTwelveHours, config.timestampSeconds)
            it.text(font, "[$sample]", left + 30, y + 16, Theme.opaque(config.timestampColor), false)
        }
        val label = text("options.timestamp_color")
        addColorPicker(y + 6, 16, left + 30 + SAMPLE_WIDTH, right - 5, label, { config.timestampColor }) {
            config.timestampColor = it
            Noisegate.saveAndApply()
        }
    }

    // Shared parts

    /** Lays out the rows of [items] that fit on the screen at the current scroll position. */
    private fun <T> forEachVisible(items: List<T>, row: (index: Int, item: T, y: Int) -> Unit) {
        maxScroll = (items.size - visibleRows).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)
        for (index in scroll until minOf(scroll + visibleRows, items.size)) {
            row(index, items[index], listTop + (index - scroll) * ROW_HEIGHT)
        }
        if (maxScroll > 0) drawScrollbar(visibleRows * ROW_HEIGHT - 2, visibleRows, items.size)
    }

    /** Shows which part of the [total] entries is on the screen. */
    private fun drawScrollbar(trackHeight: Int, shown: Int, total: Int) {
        val thumbHeight = (trackHeight * shown / total).coerceAtLeast(8)
        val thumbY = listTop + (trackHeight - thumbHeight) * scroll / maxScroll
        draw {
            it.fill(right + 4, listTop, right + 6, listTop + trackHeight, Theme.CARD)
            it.fill(right + 4, thumbY, right + 6, thumbY + thumbHeight, Theme.BORDER_LIGHT)
        }
    }

    /** Whether the rows are wide enough to show the pattern next to the name. */
    private val showsPatterns: Boolean get() = contentWidth >= 480

    /** A card with an icon, a name and details. [reserved] is the space on the right for buttons. */
    private fun drawRow(y: Int, icon: Icon, color: () -> Int, name: String, details: String, reserved: Int, pattern: String = "") {
        draw { it.fillFramed(left, y, contentWidth, ROW_HEIGHT - 2, Theme.CARD, Theme.BORDER) }
        drawTile(icon, left + 4, y + 4, color)
        var textWidth = contentWidth - 30 - reserved
        if (pattern.isNotBlank() && showsPatterns) {
            val patternWidth = textWidth / 2 - 8
            textWidth /= 2
            val x = left + 30 + textWidth
            val shown = font.shorten(pattern, patternWidth - 10)
            draw { it.fillBox(x, y + 6, font.width(shown) + 10, 16, Theme.FIELD) }
            drawText(shown, x + 5, y + 10, Theme.TEXT_MUTED, patternWidth)
        }
        drawText(name, left + 30, y + 5, maxWidth = textWidth)
        drawText(details, left + 30, y + 16, Theme.TEXT_MUTED, textWidth)
    }

    private fun drawEmpty(icon: Icon, key: String) {
        val message = font.shorten(text(key).string, contentWidth)
        val center = left + contentWidth / 2
        val y = (listTop + bottom - 30) / 2 - 18
        drawTile(icon, center - 10, y) { Theme.TEXT_MUTED }
        drawText(message, center - font.width(message) / 2, y + 26, Theme.TEXT_MUTED)
    }

    private fun addIconButton(x: Int, y: Int, icon: Icon, label: Component, color: Int = Theme.TEXT_MUTED, onClick: () -> Unit) =
        add(FlatButton(x, y, 16, 16, label, icon, ButtonStyle.QUIET, color = color, showLabel = false, onClick = onClick))
            .withTooltip(label)

    private fun <T> addListActions(items: MutableList<T>, index: Int, y: Int, x: Int, onEdit: () -> Unit) {
        fun addAction(position: Int, icon: Icon, key: String, color: Int = Theme.TEXT_MUTED, onClick: () -> Unit) =
            addIconButton(x + position * 17, y + 6, icon, text("action.$key"), color, onClick)

        addAction(0, Icon.UP, "move_up") { change { items.add(index - 1, items.removeAt(index)) } }.active = index > 0
        addAction(1, Icon.DOWN, "move_down") { change { items.add(index + 1, items.removeAt(index)) } }.active = index < items.lastIndex
        addAction(2, Icon.EDIT, "edit", onClick = onEdit)
        addAction(3, Icon.DELETE, "delete", Theme.DANGER) { change { items.removeAt(index) } }
    }

    private fun change(edit: NoisegateConfig.() -> Unit) {
        config.edit()
        Noisegate.saveAndApply()
        rebuildWidgets()
    }

    private fun <T> MutableList<T>.store(index: Int?, item: T) {
        if (index == null) add(item) else this[index] = item
    }

    override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        if (page == Page.DECK && config.deck.wheel) {
            wheelPage = Math.floorMod(wheelPage - scrollY.toInt(), previewPages())
            return true
        }
        val target = (scroll - scrollY.toInt()).coerceIn(0, maxScroll)
        if (target != scroll) {
            scroll = target
            rebuildWidgets()
        }
        return true
    }

    private companion object {
        const val ROW_HEIGHT = 30
        const val HEADING_HEIGHT = 14
        const val TAB_GAP = 2
        const val FADE_MILLIS = 160f
        const val FOOTER_HEIGHT = 26
        const val ICON_TAB_WIDTH = 20
        const val ACTIONS_WIDTH = 68
        const val SAMPLE_WIDTH = 80
        const val FIGURE_HEIGHT = 26
        const val FIGURE_GAP = 3
        const val LINE_STEP = 14
        const val BLOCK_TITLE_HEIGHT = 14
        const val OWN_COLOR = 0xFF60A5FA.toInt()
        const val COMPACT_BELOW = 420
        const val BAR_HEIGHT = 15
        val GITHUB: URI = URI.create("https://github.com/Timonso-1")
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
        val MERGE_WINDOWS = listOf(10, 30, 60, 300)
    }
}

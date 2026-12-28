package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.config.SettingGroup
import dev.timonso.noisegate.config.ShareCode
import dev.timonso.noisegate.core.ChatTab
import dev.timonso.noisegate.core.FilterRule
import dev.timonso.noisegate.core.NoisegateConfig
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/**
 * Choose which rules and tabs go into a code, or which ones are taken from the code in the clipboard.
 * With [from] they are taken from that profile instead, together with chosen settings.
 * With [create] they are what a new profile of that name starts with.
 */
class ShareScreen(
    parent: Screen?,
    private val from: String? = null,
    private val create: String? = null,
    private val onCreated: () -> Unit = {},
) : PanelScreen(
    when {
        create != null -> text("share.create", create)
        from != null -> text("share.from", from)
        else -> text("share.title")
    },
    parent,
) {

    /** One line of the list: a rule, a tab or a group of settings. */
    private class Entry(
        val rule: FilterRule?,
        val tab: ChatTab?,
        val setting: SettingGroup? = null,
        val isNew: Boolean = true,
        val replaces: Boolean = false,
    ) {
        // Nothing is overwritten without being chosen.
        var chosen = isNew && !replaces && setting == null
        val name: String
            get() = setting?.let { text("share.setting.${it.name.lowercase()}").string }
                ?: rule?.label ?: tab?.name.orEmpty()
        val kind: String
            get() = when {
                setting != null -> "setting"
                rule != null -> "rule"
                tab?.window != null -> "window"
                else -> "tab"
            }
        val icon: Icon
            get() = when {
                setting != null -> Icon.OPTIONS
                rule != null -> Icon.of(rule.action)
                tab?.window != null -> Icon.WINDOW
                else -> Icon.TABS
            }
        val color: Int get() = if (setting != null) Theme.TEXT_MUTED else Theme.opaque(rule?.color ?: tab?.color ?: 0)
    }

    private var importing = false
    private var entries = emptyList<Entry>()
    private var message: Component? = null
    private var scroll = 0
    private var maxScroll = 0

    private val config get() = Noisegate.config
    private val listTop: Int get() = top + HEADER_HEIGHT + 24

    /** The settings of [from], to take groups of them over. */
    private var source: NoisegateConfig? = null

    init {
        if (from == null) {
            showExport()
        } else {
            val content = Noisegate.contentOf(from)
            source = content
            showImport(ShareCode.Shared(content.rules, content.tabs))
        }
    }

    private fun showExport() {
        importing = false
        scroll = 0
        message = null
        entries = config.rules.map { Entry(it, null) } + config.tabs.map { Entry(null, it) }
    }

    /** Reads the clipboard anew. What is there already cannot be chosen. */
    private fun showImport(shared: ShareCode.Shared?) {
        importing = true
        scroll = 0
        message = if (shared == null) text("share.import.invalid") else null
        val content = source
        val settings = if (content == null) emptyList() else SettingGroup.entries.filter { it.differs(content, config) }
        entries = shared?.rules.orEmpty().map(::entryFor) + shared?.tabs.orEmpty().map(::entryFor) +
            settings.map { Entry(null, null, it) }
    }

    private fun entryFor(rule: FilterRule) = Entry(
        rule,
        null,
        isNew = ShareCode.isNew(config, rule),
        replaces = ShareCode.indexToReplace(config, rule) >= 0,
    )

    private fun entryFor(tab: ChatTab) = Entry(
        null,
        tab,
        isNew = ShareCode.isNew(config, tab),
        replaces = ShareCode.indexToReplace(config, tab) >= 0,
    )

    private fun readClipboard(): ShareCode.Shared? = ShareCode.decode(minecraft.keyboardHandler.clipboard)

    override fun build() {
        drawHeader(title.string)
        if (from == null && create == null) addModeButtons()
        val info = message ?: when {
            create != null -> text("share.create.info")
            from != null -> text("share.from.info", Noisegate.profile)
            importing -> text("share.import.info")
            else -> text("share.export.info")
        }
        drawText(info.string, left, top + HEADER_HEIGHT + 9, Theme.TEXT_MUTED)

        val rows = ((bottom - 30 - listTop) / ROW).coerceAtLeast(1)
        maxScroll = (entries.size - rows).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)
        for (index in scroll until minOf(scroll + rows, entries.size)) addRow(entries[index], listTop + (index - scroll) * ROW)
        if (maxScroll > 0) {
            val track = rows * ROW
            val thumb = (track * rows / entries.size).coerceAtLeast(10)
            val thumbY = listTop + (track - thumb) * scroll / maxScroll
            draw { it.fill(right + 4, thumbY, right + 6, thumbY + thumb, Theme.BORDER_LIGHT) }
        }

        addFooter()
    }

    private fun addModeButtons() {
        var x = right
        for ((key, isImport) in listOf("share.import" to true, "share.export" to false)) {
            val label = text(key)
            val width = FlatButton.widthFor(label)
            x -= width
            add(
                FlatButton(x, top + 4, width, 16, label, isOn = { importing == isImport }) {
                    if (isImport) showImport(readClipboard()) else showExport()
                    rebuildWidgets()
                },
            )
            x -= 2
        }
    }

    private fun addRow(entry: Entry, y: Int) {
        val kind = text("share.kind.${entry.kind}").string
        val switchX = right - ToggleButton.WIDTH - 5
        val replaces = text("share.import.replaces").string
        val missing = text("share.import.exists").string
        val kindRight = if (entry.isNew) switchX - 8 else right - font.width(missing) - 14
        draw {
            it.fillFramed(left, y, contentWidth, ROW - 2, Theme.CARD, Theme.BORDER)
            entry.icon.draw(it, left + 3, y + 1, entry.color)
        }
        val nameColor = if (entry.isNew) Theme.TEXT else Theme.TEXT_DISABLED
        val tagWidth = if (entry.replaces) font.width(replaces) + 8 else 0
        drawText(entry.name, left + 23, y + 5, nameColor, kindRight - font.width(kind) - tagWidth - left - 29)
        drawText(kind, kindRight - font.width(kind), y + 5, Theme.TEXT_MUTED)
        if (entry.replaces) {
            drawText(replaces, kindRight - font.width(kind) - font.width(replaces) - 8, y + 5, Theme.GOLD)
        }
        if (entry.isNew) {
            add(
                ToggleButton(switchX, y + 3, Component.literal(entry.name), { entry.chosen }) {
                    entry.chosen = !entry.chosen
                    rebuildWidgets()
                },
            )
        } else {
            drawText(missing, right - font.width(missing) - 6, y + 5, Theme.TEXT_DISABLED)
        }
    }

    private fun addFooter() {
        val y = bottom - 24
        val available = entries.filter { it.isNew }
        val chosen = available.count { it.chosen }

        val all = chosen == available.size && available.isNotEmpty()
        val toggle = text(if (all) "share.none" else "share.all")
        add(
            FlatButton(left, y, FlatButton.widthFor(toggle), 16, toggle) {
                available.forEach { it.chosen = !all }
                rebuildWidgets()
            },
        ).active = available.isNotEmpty()

        val done = if (create != null) CommonComponents.GUI_CANCEL else CommonComponents.GUI_DONE
        val doneWidth = FlatButton.widthFor(done).coerceAtLeast(DONE_WIDTH)
        add(FlatButton(right - doneWidth, y, doneWidth, 16, done, onClick = ::onClose))

        val key = when {
            create != null -> "share.create.button"
            from != null -> "share.from.button"
            importing -> "share.import.button"
            else -> "share.export.button"
        }
        val label = text(key, chosen)
        val width = FlatButton.widthFor(label, hasIcon = true)
        val x = right - doneWidth - 4 - width
        val icon = if (importing || create != null) Icon.ADD else Icon.COPY
        add(
            FlatButton(x, y, width, 16, label, icon, ButtonStyle.PRIMARY) {
                when {
                    create != null -> createChosen()
                    importing -> importChosen()
                    else -> copyChosen(x + width / 2, y)
                }
            },
        ).active = chosen > 0 || create != null // A new profile may start empty.
    }

    private fun copyChosen(x: Int, y: Int) {
        val chosen = entries.filter { it.chosen }
        CopyNotice.copy(ShareCode.encode(chosen.mapNotNull { it.rule }, chosen.mapNotNull { it.tab }), x, y)
    }

    private fun createChosen() {
        val name = create ?: return
        val chosen = entries.filter { it.chosen }
        if (!Noisegate.createProfile(name, chosen.mapNotNull { it.rule }, chosen.mapNotNull { it.tab })) return
        onCreated()
        onClose()
    }

    private fun importChosen() {
        val chosen = entries.filter { it.chosen && it.isNew }
        val shared = ShareCode.Shared(
            chosen.mapNotNull { it.rule?.copy() },
            chosen.mapNotNull { it.tab?.duplicate() },
        )
        val added = ShareCode.addTo(config, shared)
        val settings = chosen.mapNotNull { it.setting }
        source?.let { from -> settings.forEach { it.copy(from, config) } }
        Noisegate.saveAndApply()
        // What was taken over now shows as being there already.
        entries = entries.mapNotNull { entry ->
            when {
                entry.rule != null -> entryFor(entry.rule)
                entry.tab != null -> entryFor(entry.tab)
                else -> entry.takeIf { it.setting !in settings }
            }
        }.onEach { it.chosen = false }
        message = text("share.import.done", added.rules + added.tabs, added.replaced + settings.size)
        rebuildWidgets()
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
        const val ROW = 20
        const val DONE_WIDTH = 56
    }
}

package dev.timonso.noisegate.gui

import dev.timonso.noisegate.Noisegate
import dev.timonso.noisegate.Noisegate.text
import dev.timonso.noisegate.config.Profiles
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

/** Switch between profiles, take over things from one of them and create, rename or delete them. */
class ProfilesScreen(parent: Screen?) : PanelScreen(text("profiles.title"), parent) {
    private var draft = ""
    private var renaming: String? = null
    private var deleting: String? = null
    private var isNameUnusable = false
    private var scroll = 0
    private var maxScroll = 0

    private val listTop: Int get() = top + HEADER_HEIGHT + 24

    override fun build() {
        drawHeader(title.string)
        val server = Noisegate.server
        val info = when {
            isNameUnusable -> text("profiles.unusable")
            server == null -> text("profiles.info.offline")
            else -> text("profiles.info", server)
        }
        drawText(info.string, left, top + HEADER_HEIGHT + 9, if (isNameUnusable) Theme.DANGER else Theme.TEXT_MUTED)

        val names = Noisegate.profileNames
        val rows = ((bottom - 30 - listTop) / ROW).coerceAtLeast(1)
        maxScroll = (names.size - rows).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)
        for (index in scroll until minOf(scroll + rows, names.size)) addRow(names[index], listTop + (index - scroll) * ROW)
        if (maxScroll > 0) {
            val track = rows * ROW
            val thumb = (track * rows / names.size).coerceAtLeast(10)
            val thumbY = listTop + (track - thumb) * scroll / maxScroll
            draw { it.fill(right + 4, thumbY, right + 6, thumbY + thumb, Theme.BORDER_LIGHT) }
        }

        addFooter()
    }

    private fun addRow(name: String, y: Int) {
        val active = name == Noisegate.profile
        val content = Noisegate.contentOf(name)
        draw { it.fillFramed(left, y, contentWidth, ROW - 2, Theme.CARD, if (active) Theme.GOLD else Theme.BORDER) }

        var x = right - 4
        if (name != Profiles.STANDARD) {
            x = addDelete(name, x, y)
            x -= 18
            val rename = text("profiles.rename")
            add(
                FlatButton(x, y + 5, 16, 16, rename, Icon.EDIT, ButtonStyle.QUIET, color = Theme.TEXT_MUTED, showLabel = false) {
                    renaming = name
                    draft = name
                    rebuildWidgets()
                },
            ).withTooltip(rename)
        } else {
            // Keeps the other buttons in line with those of the other rows.
            x -= 34
        }

        val use = text(if (active) "profiles.active" else "profiles.use")
        val useWidth = FlatButton.widthFor(use)
        x -= useWidth + 4
        add(
            FlatButton(x, y + 5, useWidth, 16, use, style = ButtonStyle.PRIMARY) {
                Noisegate.useProfile(name)
                rebuildWidgets()
            },
        ).active = !active

        if (!active) {
            val take = text("profiles.take")
            val takeWidth = FlatButton.widthFor(take)
            x -= takeWidth + 3
            add(
                FlatButton(x, y + 5, takeWidth, 16, take) { minecraft.gui.setScreen(ShareScreen(this, name)) },
            ).withTooltip(text("profiles.take.info", name))
        }

        val width = x - left - 12
        drawText(name, left + 6, y + 4, if (active) Theme.GOLD else Theme.TEXT, width)
        drawText(text("profiles.content", content.rules.size, content.tabs.size).string, left + 6, y + 15, Theme.TEXT_MUTED, width)
    }

    /** The first click only asks, the second one deletes. Returns where the button starts. */
    private fun addDelete(name: String, rightEdge: Int, y: Int): Int {
        val asks = deleting == name
        val label = text(if (asks) "profiles.confirm" else "profiles.delete")
        val width = if (asks) FlatButton.widthFor(label) else 16
        val style = if (asks) ButtonStyle.NORMAL else ButtonStyle.QUIET
        val icon = if (asks) null else Icon.DELETE
        val button = FlatButton(rightEdge - width, y + 5, width, 16, label, icon, style, color = Theme.DANGER, showLabel = asks) {
            if (asks) Noisegate.deleteProfile(name)
            deleting = if (asks) null else name
            renaming = null
            rebuildWidgets()
        }
        add(button).withTooltip(label)
        return rightEdge - width
    }

    private fun addFooter() {
        val y = bottom - 24
        val done = CommonComponents.GUI_DONE
        add(FlatButton(right - DONE_WIDTH, y, DONE_WIDTH, 16, done, onClick = ::onClose))

        val old = renaming
        val label: Component = text(if (old == null) "profiles.new" else "profiles.rename")
        val width = FlatButton.widthFor(label)
        val buttonX = right - DONE_WIDTH - 4 - width
        val button = FlatButton(buttonX, y, width, 16, label, style = ButtonStyle.PRIMARY) {
            if (old == null) {
                // What the new profile starts with is chosen on the next screen.
                val name = Noisegate.newProfileName(draft)
                isNameUnusable = name == null
                if (name != null) {
                    minecraft.gui.setScreen(ShareScreen(this, create = name, onCreated = { draft = "" }))
                    return@FlatButton
                }
            } else {
                isNameUnusable = !Noisegate.renameProfile(old, draft)
                if (!isNameUnusable) {
                    draft = ""
                    renaming = null
                }
            }
            rebuildWidgets()
        }
        button.active = draft.isNotBlank()
        addInput(left, y, buttonX - left - 4, 16, text("profiles.name"), draft, text("profiles.name")) {
            draft = it
            button.active = it.isNotBlank()
        }.setMaxLength(Profiles.MAX_NAME)
        add(button)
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
        const val ROW = 28
        const val DONE_WIDTH = 56
    }
}

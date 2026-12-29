package dev.timonso.noisegate.core

import kotlin.math.roundToInt

/** One button of the deck: what it shows and what it sends. */
data class DeckButton(
    var name: String = "",
    /** The id of the item that is shown as icon. */
    var icon: String = "minecraft:paper",
    /** A chat message, or a command if it starts with a slash. */
    var message: String = "",
    var color: Int = 0x60A5FA,
    /** The name of the key that sends the message while playing, or empty for none. */
    var key: String = "",
) {
    val label: String get() = name.ifBlank { message }

    /** What is sent, or null if there is nothing to send. */
    fun outgoing(): Outgoing? {
        // The server throws out players who send control characters or formatting codes.
        val clean = message.filter { it >= ' ' && it != '§' && it.code != 127 }
            .trim().replace(SPACES, " ").take(MAX_MESSAGE).trim()
        val isCommand = clean.startsWith("/")
        val content = if (isCommand) clean.drop(1).trim() else clean
        return if (content.isEmpty()) null else Outgoing(content, isCommand)
    }

    /** [text] has no slash in front, even for a command. */
    data class Outgoing(val text: String, val isCommand: Boolean)

    companion object {
        /** The longest message Minecraft accepts. */
        const val MAX_MESSAGE = 256
        const val MAX_NAME = 32
        private val SPACES = Regex(" {2,}")
    }
}

/** Buttons that send messages when they are clicked, like a small stream deck inside the game. */
data class Deck(
    var enabled: Boolean = false,
    /** Keeps the deck on the screen while playing, not only while it is opened. */
    var onScreen: Boolean = false,
    var keepOpen: Boolean = false,
    /** Opens as a wheel like the one for emotes, instead of as a grid. */
    var wheel: Boolean = false,
    /** The wheel stays open after a tap of the key, instead of only while the key is held. */
    var wheelToggle: Boolean = false,
    var columns: Int = 4,
    /** Where the deck is, as the share of the free space to its left and above it. */
    var x: Double = 1.0,
    var y: Double = 0.5,
    var buttons: MutableList<DeckButton> = mutableListOf(),
) {
    /** A copy that shares nothing with this one. */
    fun duplicate(): Deck = copy(buttons = buttons.map { it.copy() }.toMutableList())

    fun buttonFor(key: String): DeckButton? = buttons.firstOrNull { it.key.isNotEmpty() && it.key == key }

    /** Whether a button other than the one at [except] is already shown as [label]. Case does not matter. */
    fun hasLabel(label: String, except: Int? = null): Boolean = buttons.withIndex()
        .any { (index, button) -> index != except && button.label.trim().equals(label.trim(), ignoreCase = true) }

    /** Puts [button] at [index], or at the end. A key belongs to one button only, so others lose it. */
    fun store(index: Int?, button: DeckButton) {
        if (button.key.isNotEmpty()) buttons.filter { it.key == button.key }.forEach { it.key = "" }
        if (index == null) buttons.add(button) else buttons[index] = button
    }

    companion object {
        const val MAX_BUTTONS = 24
        val COLUMNS = 3..6
    }
}

/** Where the parts of a deck are on a screen. */
class DeckLayout(deck: Deck, private val screenWidth: Int, private val screenHeight: Int) {
    private val columns = deck.columns.coerceIn(Deck.COLUMNS)
    private val rows = ((deck.buttons.size + columns - 1) / columns).coerceAtLeast(1)

    private val width = 2 * PADDING + columns * (KEY_WIDTH + GAP) - GAP
    private val height = HEADER + rows * (KEY_HEIGHT + GAP) - GAP + PADDING

    private val freeWidth = (screenWidth - width).coerceAtLeast(0)
    private val freeHeight = (screenHeight - height).coerceAtLeast(0)

    val area = Area((deck.x.coerceIn(0.0, 1.0) * freeWidth).roundToInt(), (deck.y.coerceIn(0.0, 1.0) * freeHeight).roundToInt(), width, height)

    fun key(index: Int): Area = Area(
        area.x + PADDING + index % columns * (KEY_WIDTH + GAP),
        area.y + HEADER + index / columns * (KEY_HEIGHT + GAP),
        KEY_WIDTH,
        KEY_HEIGHT,
    )

    /** Stores the place at which the top left corner of [deck] would be at [left] and [top]. */
    fun moveTo(deck: Deck, left: Int, top: Int) {
        if (freeWidth > 0) deck.x = (left.toDouble() / freeWidth).coerceIn(0.0, 1.0)
        if (freeHeight > 0) deck.y = (top.toDouble() / freeHeight).coerceIn(0.0, 1.0)
    }

    companion object {
        const val KEY_WIDTH = 40
        const val KEY_HEIGHT = 34
        const val GAP = 2
        const val PADDING = 3
        const val HEADER = 17
    }
}

/** Keeps buttons from being pressed so fast that the server takes it for spam. */
class Cooldown(private val millis: Long) {
    private var usedAt: Long? = null

    fun tryUse(now: Long): Boolean {
        if (remaining(now) > 0f) return false
        usedAt = now
        return true
    }

    /** From 1 right after a use down to 0 once it is ready again. */
    fun remaining(now: Long): Float {
        val passed = now - (usedAt ?: return 0f)
        return ((millis - passed).toFloat() / millis).coerceIn(0f, 1f)
    }
}

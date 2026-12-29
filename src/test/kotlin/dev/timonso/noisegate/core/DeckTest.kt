package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeckTest {

    @Test
    fun tellsMessagesAndCommandsApart() {
        assertEquals(DeckButton.Outgoing("gg", isCommand = false), DeckButton(message = "  gg ").outgoing())
        assertEquals(DeckButton.Outgoing("spawn", isCommand = true), DeckButton(message = "/spawn").outgoing())
        assertNull(DeckButton(message = "   ").outgoing())
        assertNull(DeckButton(message = "/ ").outgoing())
    }

    @Test
    fun removesWhatTheServerDoesNotAccept() {
        assertEquals("a b", DeckButton(message = "a\n  §b").outgoing()!!.text)
        assertEquals(DeckButton.MAX_MESSAGE, DeckButton(message = "x".repeat(300)).outgoing()!!.text.length)
    }

    @Test
    fun keysStayInsideTheDeckAndTheScreen() {
        val deck = Deck(columns = 3, buttons = MutableList(7) { DeckButton(message = "$it") })
        val layout = DeckLayout(deck, 480, 270)
        assertTrue(layout.area.x >= 0 && layout.area.right <= 480 && layout.area.bottom <= 270)
        val keys = (0 until 7).map(layout::key)
        assertEquals(keys[0].x, keys[3].x)
        assertTrue(keys[3].y >= keys[0].bottom)
        assertTrue(keys.all { it.x >= layout.area.x && it.right <= layout.area.right && it.bottom <= layout.area.bottom })
    }

    @Test
    fun remembersWhereItWasMoved() {
        val deck = Deck(buttons = mutableListOf(DeckButton(message = "gg")))
        DeckLayout(deck, 480, 270).moveTo(deck, 100, 50)
        val moved = DeckLayout(deck, 480, 270).area
        assertEquals(100 to 50, moved.x to moved.y)
    }

    @Test
    fun aKeyBelongsToOneButton() {
        val deck = Deck(buttons = mutableListOf(DeckButton(message = "gg", key = "key.keyboard.j")))
        deck.store(null, DeckButton(message = "hi", key = "key.keyboard.j"))
        assertEquals("hi", deck.buttonFor("key.keyboard.j")!!.message)
        assertEquals("", deck.buttons[0].key)
        assertNull(deck.buttonFor(""))
    }

    @Test
    fun aCopySharesNothing() {
        val deck = Deck(buttons = mutableListOf(DeckButton(message = "gg")))
        val copy = deck.duplicate()
        copy.buttons[0].message = "hi"
        assertEquals("gg", deck.buttons[0].message)
    }

    @Test
    fun waitsBetweenTwoMessages() {
        val cooldown = Cooldown(1000)
        assertTrue(cooldown.tryUse(5_000))
        assertFalse(cooldown.tryUse(5_999))
        assertTrue(cooldown.tryUse(6_000))
        assertEquals(0.5f, cooldown.remaining(6_500))
    }

    @Test
    fun knowsWhichNamesAreTaken() {
        val deck = Deck(buttons = mutableListOf(DeckButton(name = "Hallo", message = "hi"), DeckButton(message = "gg")))
        assertEquals(true, deck.hasLabel("hallo "))
        assertEquals(true, deck.hasLabel("gg"))
        assertEquals(false, deck.hasLabel("Hallo", except = 0))
        assertEquals(false, deck.hasLabel("Tschüss"))
    }
}

package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals

class WindowPlacementTest {

    @Test
    fun staysAtTheEdgeWhenTheScreenChanges() {
        val placement = WindowPlacement(x = 1.0, y = 1.0, width = 200, lines = 10)
        assertEquals(Area(440, 270, 200, 90), placement.areaOn(640, 360))
        assertEquals(Area(1080, 630, 200, 90), placement.areaOn(1280, 720))
    }

    @Test
    fun placingAndReadingGivesTheSameArea() {
        val area = Area(123, 45, 180, 63)
        val placement = WindowPlacement().also { it.place(area, 640, 360) }
        assertEquals(area, placement.areaOn(640, 360))
    }

    @Test
    fun neverLeavesTheScreen() {
        val placement = WindowPlacement(x = 5.0, y = -2.0, width = 9999, lines = 9999)
        assertEquals(Area(0, 0, 320, 234), placement.areaOn(320, 240))
        placement.place(Area(-50, 900, 100, 90), 640, 360)
        assertEquals(Area(0, 270, 100, 90), placement.areaOn(640, 360))
    }

    @Test
    fun snapsToScreenAndOtherWindows() {
        val other = Area(100, 100, 100, 90)
        fun snap(area: Area) = Snapping.snap(area, listOf(other), 640, 360)
        assertEquals(Area(0, 270, 50, 90), snap(Area(4, 268, 50, 90)))
        assertEquals(Area(200, 100, 50, 90), snap(Area(203, 97, 50, 90)))
        assertEquals(Area(300, 230, 50, 90), snap(Area(300, 230, 50, 90)))
    }
}

class WindowLayoutTest {

    private val top = Area(0, 20, 200, 90)
    private val bottom = Area(0, 250, 200, 90)

    @Test
    fun withoutTitleTheTextGetsEverything() {
        val layout = WindowLayout(top, 360, showsTitle = false)
        assertEquals(null, layout.title)
        assertEquals(top, layout.text)
        assertEquals(10, layout.lines)
    }

    @Test
    fun titleKeepsTheTextInPlace() {
        val hanging = WindowLayout(top, 360, showsTitle = true)
        assertEquals(top.y, hanging.text.y)
        assertEquals(top.bottom, hanging.title!!.bottom)

        val standing = WindowLayout(bottom, 360, showsTitle = true)
        assertEquals(bottom.bottom, standing.text.bottom)
        assertEquals(bottom.y, standing.title!!.y)
        assertEquals(8, standing.lines)
    }

    @Test
    fun canBeForcedToStand() {
        val layout = WindowLayout(top, 360, showsTitle = true, mayHang = false)
        assertEquals(top.bottom, layout.text.bottom)
        assertEquals(top.y, layout.title!!.y)
    }

    @Test
    fun smallWindowsHaveTheirTitleOutside() {
        assertEquals(Area(0, 38, 200, 12), WindowLayout(Area(0, 20, 200, 18), 360, showsTitle = true).title)
        assertEquals(Area(0, 330, 200, 12), WindowLayout(Area(0, 342, 200, 18), 360, showsTitle = true).title)
    }
}

class TabFilterTest {

    @Test
    fun combinesAllConditions() {
        val filter = TabFilter(ChatTab(scope = MessageScope.SYSTEM, pattern = "^\\[[+-]]", mode = MatchMode.REGEX))
        assertEquals(true, filter.shows("[+] Steve", fromPlayer = false, highlighted = false))
        assertEquals(false, filter.shows("[+] Steve", fromPlayer = true, highlighted = false))
        assertEquals(false, filter.shows("[x] Steve", fromPlayer = false, highlighted = false))
    }

    @Test
    fun withoutPatternEverythingMatches() {
        assertEquals(true, TabFilter(ChatTab()).shows("hi", fromPlayer = true, highlighted = false))
        assertEquals(false, TabFilter(ChatTab(onlyHighlighted = true)).shows("hi", fromPlayer = true, highlighted = false))
    }

    @Test
    fun highlightedOnlyKeepsOutMatchingMessages() {
        val filter = TabFilter(ChatTab(pattern = "\\b(ggs?|gz|hh)\\b", mode = MatchMode.REGEX, onlyHighlighted = true))
        assertEquals(false, filter.shows("<Steve> GG", fromPlayer = true, highlighted = false))
        assertEquals(true, filter.shows("<Steve> GG", fromPlayer = true, highlighted = true))
        assertEquals(true, filter.matchesPattern("<Steve> GG"))
        assertEquals(false, filter.matchesPattern("<Steve> egg"))
    }

    @Test
    fun invalidPatternMatchesNothing() {
        assertEquals(false, TabFilter(ChatTab(pattern = "(", mode = MatchMode.REGEX)).shows("(", fromPlayer = true, highlighted = false))
    }

    @Test
    fun duplicateHasItsOwnWindow() {
        val tab = ChatTab(window = WindowPlacement())
        tab.duplicate().window!!.width = 1
        assertEquals(WindowPlacement(), tab.window)
    }
}

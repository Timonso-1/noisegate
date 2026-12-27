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

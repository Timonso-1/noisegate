package dev.timonso.noisegate.core

import kotlin.test.Test
import kotlin.test.assertEquals

class WindowGroupsTest {

    private val joins = "Joins" to WindowPlacement(1.0, 0.3, 160, 10)
    private val spam = "Spam" to WindowPlacement(0.0, 0.5, 120, 6)
    private val deaths = "Deaths" to WindowPlacement(1.0, 0.3, 160, 10)

    @Test
    fun windowsInTheSamePlaceShareIt() {
        val groups = WindowGroups.of(listOf(joins, spam, deaths)) { it.second }
        assertEquals(listOf(listOf(joins, deaths), listOf(spam)), groups)
    }

    @Test
    fun showsTheChosenWindowOtherwiseTheFirst() {
        val group = listOf(joins, deaths)
        assertEquals(joins, WindowGroups.front(group, emptySet()) { it.first })
        assertEquals(deaths, WindowGroups.front(group, setOf("Deaths")) { it.first })
    }

    @Test
    fun tabsShareTheSpaceIfTheyDoNotFit() {
        assertEquals(listOf(30, 50), WindowGroups.tabWidths(listOf(30, 50), 100))
        assertEquals(listOf(30, 30), WindowGroups.tabWidths(listOf(30, 50), 60))
    }
}

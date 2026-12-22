package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Test

/** The rules behind the screen reader support of drawer and folder tiles. The nodes themselves are checked on the device. */
class BoardA11yLabelsTest {
    @Test
    fun aTileIsSpokenByItsName() {
        assertEquals("Maps", BoardA11yRules.spoken(" Maps "))
        assertEquals("App without a name", BoardA11yRules.spoken("  "))
    }

    @Test
    fun onlyTheTopWindowIsWithinReach() {
        assertEquals(0, BoardA11yRules.activeLayer(listOf(true)))
        assertEquals(0, BoardA11yRules.activeLayer(listOf(true, false)))        // an undo bar does not hide the home
        assertEquals(2, BoardA11yRules.activeLayer(listOf(true, true, true)))   // a popup over Settings over the home
        assertEquals(1, BoardA11yRules.activeLayer(listOf(true, true, false)))
        assertEquals(-1, BoardA11yRules.activeLayer(emptyList()))
    }
}

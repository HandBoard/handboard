package com.handboard.launcher.board

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D3: the Show dock background setting hides and shows the dock bar. */
class BoardDockLookTest {

    @Test
    fun settingOnAlwaysDrawsTheBar() {
        assertTrue(BoardDockLook.barVisible(true, false))
        assertTrue(BoardDockLook.barVisible(true, true))
    }

    @Test
    fun settingOffHidesTheBar() {
        assertFalse(BoardDockLook.barVisible(false, false))
    }

    @Test
    fun aDragShowsTheBarSoTheDropPlaceIsVisible() {
        assertTrue(BoardDockLook.barVisible(false, true))
    }
}

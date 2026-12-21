package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D2: the Dim wallpaper setting darkens the wallpaper on the home screen. */
class BoardDimTest {

    @Test
    fun offMeansNoDimAtAnyAmount() {
        for (percent in listOf(-10, 0, 20, 50, 100, 400)) assertEquals("percent $percent", 0, BoardDim.alpha(false, percent))
    }

    @Test
    fun anUntouchedInstallLooksAsBefore() {
        // The Settings rows start as: Dim wallpaper off, Dim amount 20.
        assertEquals(0, BoardDim.alpha(false, 20))
    }

    @Test
    fun onGivesTheSameStrengthAsTheSettingsPreview() {
        // The preview in Settings draws black at percent * 255 / 100.
        assertEquals(0, BoardDim.alpha(true, 0))
        assertEquals(51, BoardDim.alpha(true, 20))
        assertEquals(127, BoardDim.alpha(true, 50))
        assertEquals(255, BoardDim.alpha(true, 100))
        for (percent in 0..100) assertEquals("percent $percent", percent * 255 / 100, BoardDim.alpha(true, percent))
    }

    @Test
    fun aSavedAmountOutsideTheSliderIsClamped() {
        assertEquals(100, BoardDim.MAX_PERCENT)
        assertEquals(0, BoardDim.alpha(true, -1))
        assertEquals(0, BoardDim.alpha(true, Int.MIN_VALUE))
        assertEquals(255, BoardDim.alpha(true, 101))
        assertEquals(255, BoardDim.alpha(true, Int.MAX_VALUE))
    }

    @Test
    fun moreAmountIsNeverLighter() {
        var last = 0
        for (percent in 0..100) {
            val a = BoardDim.alpha(true, percent)
            assertTrue("percent $percent gives $a", a in 0..255)
            assertTrue("percent $percent is lighter than ${percent - 1}", a >= last)
            last = a
        }
    }
}

package com.handboard.launcher.board

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, Home icons. */
class BoardHomeIconStyleTest {
    @Test
    fun everyFontOfTheRowHasALookOfItsOwn() {
        val row = BoardSettingsSpec.ROWS.first { it.key == "homeLabelFont" }
        val looks = row.opts.map { BoardHomeIconStyle.family(it.first) }
        assertEquals(looks.size, looks.toSet().size)
        assertNull(BoardHomeIconStyle.family(row.def as String)); assertNull(BoardHomeIconStyle.family(null)); assertNull(BoardHomeIconStyle.family("?"))
        assertNotNull(BoardHomeIconStyle.family("Black"))
    }

    @Test
    fun theDefaultsShowTheMenuAsItWas() {
        assertEquals(BoardHomeIconStyle.Menu(4, true, true), BoardHomeIconStyle.menu(true, 4, true, true))
        assertEquals(0, BoardHomeIconStyle.menu(false, 4, true, true).shortcuts)
        assertEquals(5, BoardHomeIconStyle.menu(true, 99, true, true).shortcuts)
    }

    @Test
    fun iconsMoveALittleAndNotTogether() {
        val a = (0L..600L step 8).map { BoardHomeIconStyle.jiggle("a:one", it) }; val b = (0L..600L step 8).map { BoardHomeIconStyle.jiggle("a:two", it) }
        assertTrue(a.all { abs(it) <= BoardHomeIconStyle.TILT + 0.001 }); assertTrue(a.max() > 1f && a.min() < -1f); assertTrue(a != b)
    }
}

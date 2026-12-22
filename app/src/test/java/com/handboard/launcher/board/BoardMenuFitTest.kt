package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D58: a long-press menu stays fully on screen. */
class BoardMenuFitTest {

    @Test
    fun aMenuNearTheBottomEdgeMovesUpSoItFits() {
        val top = BoardMenuFit.top(780, 300, 800, 16)
        assertEquals(484, top)
        assertTrue(BoardMenuFit.fits(100, top, 240, 300, 1280, 800, 16))
    }

    @Test
    fun aMenuAtTheRightEdgeMovesLeftSoItFits() {
        val left = BoardMenuFit.left(300, 240, 360, 16)
        assertEquals(104, left)
        assertTrue(BoardMenuFit.fits(left, 100, 240, 200, 360, 640, 16))
    }

    @Test
    fun aMenuOffTheLeftEdgeMovesRight() {
        assertEquals(16, BoardMenuFit.left(-30, 240, 360, 16))
    }

    @Test
    fun aDockAppMenuOnTabletLandscapeFitsInsideTheScreen() {
        assertFalse(BoardMenuFit.fits(900, 760, 237, 288, 1280, 800, 16))
        val top = BoardMenuFit.top(760, 288, 800, 16)
        assertEquals(496, top)
        assertEquals(784, top + 288)
        assertTrue(BoardMenuFit.fits(900, top, 237, 288, 1280, 800, 16))
    }

    @Test
    fun aMenuThatFitsKeepsItsAnchor() {
        assertEquals(200, BoardMenuFit.top(200, 300, 800, 16))
        assertEquals(100, BoardMenuFit.left(100, 240, 1280, 16))
        assertEquals(0, BoardMenuFit.left(0, 0, 360, 0))
    }

    @Test
    fun aMenuTallerThanTheScreenStartsAtTheNearEdgeAndIsReported() {
        val top = BoardMenuFit.top(100, 900, 800, 16)
        assertEquals(16, top)
        assertFalse(BoardMenuFit.fits(100, top, 240, 900, 1280, 800, 16))
    }

    @Test
    fun theMarginCountsAsOutside() {
        assertTrue(BoardMenuFit.fits(16, 16, 100, 100, 132, 132, 16))
        assertFalse(BoardMenuFit.fits(15, 16, 100, 100, 132, 132, 16))
        assertFalse(BoardMenuFit.fits(16, 17, 100, 100, 132, 132, 16))
    }
}

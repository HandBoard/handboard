package com.handboard.launcher.board

import com.handboard.launcher.board.BoardDrawerLook.Look
import com.handboard.launcher.board.BoardDrawerLook.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, App drawer. */
class BoardDrawerLookTest {
    @Test
    fun theDefaultsKeepTheDrawerAsItIs() {
        val l = BoardDrawerLook.look(null, 0, 100, true)
        assertEquals(Look(), l)
        assertEquals(3, BoardDrawerLook.columns(l, 340f, 96f))
        assertEquals(56f, BoardDrawerLook.icon(l, 56f, 96f), 0f)
        assertEquals(92f, BoardDrawerLook.rowHeight(l, 56f, 1f), 0f)
        assertEquals(BoardDrawerLook.Frame(0.84f, 0.86f, 255), BoardDrawerLook.frame(Style.CARD))
    }

    @Test
    fun everyChoiceDoesSomething() {
        assertEquals(Style.TRANSPARENT, BoardDrawerLook.look("Transparent", 0, 100, true).style)
        assertEquals(Style.FULL, BoardDrawerLook.look("Full screen", 0, 100, true).style)
        assertEquals(Style.CARD, BoardDrawerLook.look("something else", 0, 100, true).style)
        assertEquals(1f, BoardDrawerLook.frame(Style.FULL).width, 0f)
        assertTrue(BoardDrawerLook.frame(Style.TRANSPARENT).alpha < 255)
        assertTrue(BoardDrawerLook.rowHeight(Look(labels = false), 56f, 1f) < 92f)
    }

    @Test
    fun columnsAndIconsAlwaysFit() {
        for (width in listOf(300f, 340f, 700f, 1100f)) for (wanted in 1..20) for (size in 10..200 step 10) {
            val l = BoardDrawerLook.look(null, wanted, size, true)
            val n = BoardDrawerLook.columns(l, width, 96f)
            assertTrue(n in 1..12 && width / n >= 57f)
            assertTrue(BoardDrawerLook.icon(l, 56f, width / n) <= width / n)
        }
        assertEquals(5, BoardDrawerLook.columns(BoardDrawerLook.look(null, 5, 100, true), 700f, 96f))
    }
}

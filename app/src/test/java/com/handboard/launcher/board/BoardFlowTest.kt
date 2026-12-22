package com.handboard.launcher.board

import com.handboard.launcher.board.BoardFlow.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tiles and widgets on one page. */
class BoardFlowTest {
    private val one = BoardFlow.ONE
    private fun cells(s: List<BoardFlow.Spot>) = s.flatMap { p -> (0 until p.h).flatMap { y -> (0 until p.w).map { x -> p.col + x to p.row + y } } }

    @Test
    fun appsAloneStandInRows() {
        val s = BoardFlow.place(List(6) { one }, 4, 5)
        assertEquals(listOf(0, 1, 2, 3, 0, 1), s.map { it.col }); assertEquals(listOf(0, 0, 0, 0, 1, 1), s.map { it.row })
    }

    @Test
    fun appsFlowAroundAWidget() {
        val s = BoardFlow.place(listOf(one, Size(2, 2), one, one, one), 4, 5)
        assertEquals(listOf(0 to 0, 1 to 0, 3 to 0, 0 to 1, 3 to 1), s.map { it.col to it.row })
    }

    @Test
    fun nothingOverlapsAndNothingIsLost() {
        val r = java.util.Random(7)
        repeat(400) {
            val cols = 3 + r.nextInt(4); val rows = 3 + r.nextInt(5)
            val sizes = List(1 + r.nextInt(12)) { if (r.nextInt(3) == 0) Size(1 + r.nextInt(6), 1 + r.nextInt(6)) else one }
            val s = BoardFlow.place(sizes, cols, rows); val c = cells(s)
            assertEquals(sizes.size, s.size); assertEquals("overlap in $sizes", c.size, c.toSet().size); assertTrue(c.all { it.first in 0 until cols })
            val pages = BoardPageLayout.fit(listOf(sizes)) { BoardFlow.fits(it, cols, rows) }
            assertEquals(sizes, pages.flatten()); assertTrue(pages.all { BoardFlow.fits(it, cols, rows) })
        }
    }

    @Test
    fun aBiggerWidgetStaysAndAppsMakeRoom() {
        val page = List(14) { one } + Size(4, 3)
        val out = BoardFlow.widgetsFirst(page, 4, 5) { it }
        assertEquals(page.size, out.size); assertEquals(8, out.indexOfFirst { !it.single })          // two rows of apps, then the widget
        val pages = BoardPageLayout.fit(listOf(out)) { BoardFlow.fits(it, 4, 5) }
        assertEquals(listOf(9, 6), pages.map { it.size }); assertTrue(pages[0].any { !it.single })
        assertEquals(page, BoardFlow.widgetsFirst(page, 4, 7) { it })                                 // enough room: nothing moves
    }

    @Test
    fun aWidgetIsNeverBiggerThanThePage() {
        assertTrue(BoardFlow.fits(listOf(Size(9, 9)), 4, 5)); assertFalse(BoardFlow.fits(listOf(Size(9, 9), one), 4, 5))
    }

    @Test
    fun sizesFromPixelsAndFromTheFinger() {
        assertEquals(1, BoardFlow.cells(40f, 100f, 60f, 4)); assertEquals(3, BoardFlow.cells(250f, 100f, 60f, 4)); assertEquals(4, BoardFlow.cells(900f, 100f, 60f, 4))
        assertEquals(1, BoardFlow.pulled(90f, 100f, 60f, 4)); assertEquals(2, BoardFlow.pulled(140f, 100f, 60f, 4)); assertEquals(1, BoardFlow.pulled(-50f, 100f, 60f, 4))
    }

    @Test
    fun savedSizesComeBack() {
        val m = mapOf(12 to Size(2, 1), 7 to Size(4, 2))
        assertEquals(m, BoardFlow.parse(BoardFlow.encode(m))); assertTrue(BoardFlow.parse("x;1:2;:::").isEmpty()); assertTrue(BoardFlow.parse(null).isEmpty())
        assertEquals(12, BoardFlow.idOf(BoardFlow.token(12))); assertEquals(null, BoardFlow.idOf("a:w"))
    }

    @Test
    fun aDraggedAppGoesBesideAWidgetNotIntoIt() {
        val spots = BoardFlow.place(listOf(Size(2, 2), one), 4, 5)
        assertEquals(BoardDragRules.Aim(-1, 0), BoardDragRules.aim(60f, 100f, 100f, 120f, 60f, 64f, spots, -1, 4) { it != 0 })
        assertEquals(BoardDragRules.Aim(-1, 1), BoardDragRules.aim(140f, 100f, 100f, 120f, 60f, 64f, spots, -1, 4) { it != 0 })
        assertEquals(BoardDragRules.Aim(1, -1), BoardDragRules.aim(230f, 30f, 100f, 120f, 60f, 64f, spots, -1, 4) { it != 0 })
    }
}

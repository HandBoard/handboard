package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every number of rows and columns fits every screen. */
class BoardGridSizeTest {
    private val screens = listOf(411 to 891, 360 to 640, 360 to 780, 891 to 411, 673 to 841, 1280 to 800, 800 to 1280, 1006 to 601, 1600 to 900)

    @Test
    fun theUsualGridIsNotTouched() {
        val a = BoardEngine.layout(411, 891)
        assertSame(a, BoardGridSize.fit(a, 5, 4))
    }

    @Test
    fun tilesStayInsideAndApart() {
        for ((w, h) in screens) for (rows in BoardGridSize.ROW_RANGE) for (cols in BoardGridSize.COL_RANGE) {
            val a = BoardEngine.layout(w, h); val b = BoardGridSize.fit(a, rows, cols); val at = "$w x $h, $rows rows, $cols columns: $b"
            assertTrue(at, b.t in 30..a.t && b.th in 30..a.th)
            assertTrue(at, b.pitchX - b.t >= 8 && b.pitch - b.th - b.label >= 5)
            assertTrue(at, b.m >= 0 && b.m + (cols - 1) * b.pitchX + b.t <= b.L + 0.5)
            assertTrue(at, b.top >= minOf(b.status, a.top) && b.top + b.leafH <= a.top + a.leafH + a.belowPage + 1)
            assertEquals(at, (rows - 1) * b.pitch + b.th + b.label, b.leafH)
        }
    }

    @Test
    fun theFirstRowStaysWhereItIsWithFewerRows() {
        val a = BoardEngine.layout(411, 891)
        for (rows in 3..5) assertEquals(a.top, BoardGridSize.fit(a, rows, 5).top)
    }

    @Test
    fun aSmallerGridLosesNothingAndTheOldPagesComeBack() {
        val apps = (1..33).map { "a:$it" }; val saved = BoardPageLayout.encode(listOf(apps.take(20), apps.drop(20)))
        for (r in BoardGridSize.ROW_RANGE) for (c in BoardGridSize.COL_RANGE) {
            val size = BoardGridSize.capacity(r, c); val pages = BoardPageLayout.pagesFromSaved(saved, apps, size)
            assertEquals(apps, pages.flatten()); assertTrue(pages.all { it.size <= size })
        }
        assertEquals(listOf(20, 13), BoardPageLayout.pagesFromSaved(saved, apps, 20).map { it.size })
    }

    @Test
    fun oldSavedNumbersAreBroughtIntoRange() {
        assertEquals(7, BoardGridSize.rows(12)); assertEquals(6, BoardGridSize.cols(12)); assertEquals(3, BoardGridSize.cols(0))
    }
}

package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pages under the finger. */
class BoardPagingTest {
    @Test
    fun thePageGoesWithTheFingerAndResistsAtTheEnds() {
        assertEquals(-240f, BoardPaging.offset(-240f, 1000f, true, false), 0f)
        assertEquals(100f, BoardPaging.offset(300f, 1000f, true, false), 0.01f)
        assertEquals(-100f, BoardPaging.offset(-300f, 1000f, false, true), 0.01f)
        assertEquals(-1000f, BoardPaging.offset(-4000f, 1000f, false, false), 0f)
    }

    @Test
    fun aFlickOrAThirdOfThePageTurnsIt() {
        fun go(off: Float, v: Float, first: Boolean = false, last: Boolean = false) = BoardPaging.settle(off, v, 1000f, first, last, 800f)
        assertEquals(1, go(-60f, -1500f)); assertEquals(-1, go(60f, 1500f))
        assertEquals(1, go(-400f, -100f)); assertEquals(0, go(-200f, -100f))
        assertEquals(0, go(-500f, 1500f))                       // thrown back
        assertEquals(0, go(60f, 1500f, first = true)); assertEquals(0, go(-600f, -1500f, last = true))
    }

    @Test
    fun itSettlesFromWhereTheFingerLeftIt() {
        assertEquals(700f, BoardPaging.spring(700f, -900f, 0f), 0.01f)
        val way = (0..60).map { BoardPaging.spring(700f, -900f, it / 60f) }
        assertTrue(way.zipWithNext().all { (a, b) -> b <= a + 0.5f })
        assertTrue(way[45] < 1f)
        assertTrue(BoardPaging.spring(0f, 0f, 0.3f) == 0f)
    }
}

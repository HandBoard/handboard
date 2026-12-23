package com.handboard.launcher.board

import com.handboard.launcher.board.BoardHomePadding.Pad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The room around the icons. */
class BoardHomePaddingTest {
    private val screens = listOf(411 to 891, 360 to 640, 360 to 780, 891 to 411, 673 to 841, 1280 to 800, 800 to 1280, 1006 to 601)

    @Test
    fun mediumIsTodaysPage() {
        val a = BoardEngine.layout(411, 891)
        assertEquals(a, BoardHomePadding.fit(a, 4, 5, Pad.MEDIUM, Pad.MEDIUM)); assertEquals(Pad.MEDIUM, BoardHomePadding.pad(null)); assertEquals(Pad.MEDIUM, BoardHomePadding.pad("?"))
        for (key in listOf("padW", "padH")) { val row = BoardSettingsSpec.ROWS.first { it.key == key }; assertEquals("Medium", row.def); assertEquals(Pad.values().map { it.label }, row.opts.map { it.first }) }
    }

    @Test
    fun iconsStayInsideAndApartOnEveryScreen() {
        for ((w, h) in screens) for (rows in BoardGridSize.ROW_RANGE) for (cols in BoardGridSize.COL_RANGE) for (x in Pad.values()) for (y in Pad.values()) {
            val a = BoardGridSize.fit(BoardEngine.layout(w, h), rows, cols); val b = BoardHomePadding.fit(a, cols, rows, x, y); val at = "$w x $h, $rows x $cols, $x $y: $b"
            assertTrue(at, b.t in 28..a.t && b.th in 28..a.th && b.pitchX - b.t >= 5 && b.pitch - b.th - b.label >= 4)
            assertTrue(at, b.m >= 0 && b.m + (cols - 1) * b.pitchX + b.t <= b.L + 1)
            assertTrue(at, b.top >= minOf(b.status, a.top) - 1 && b.top + b.leafH <= a.top + a.leafH + a.belowPage + 2)
        }
    }

    @Test
    fun everyChoiceLooksDifferentOnAPhone() {
        val a = BoardEngine.layout(411, 891)
        val across = Pad.values().map { BoardHomePadding.fit(a, 4, 5, it, Pad.MEDIUM).m }; val down = Pad.values().map { BoardHomePadding.fit(a, 4, 5, Pad.MEDIUM, it).let { l -> l.top to l.pitch } }
        assertEquals(across.sorted(), across); assertEquals(5, across.toSet().size); assertEquals(5, down.toSet().size)
    }

    @Test
    fun theScreenIsHeldTheRightWay() {
        assertEquals(1, BoardHomePadding.orientation("Portrait")); assertEquals(0, BoardHomePadding.orientation("Landscape")); assertEquals(-1, BoardHomePadding.orientation("Follow system")); assertEquals(-1, BoardHomePadding.orientation(null))
    }
}

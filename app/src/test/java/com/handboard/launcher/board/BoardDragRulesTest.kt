package com.handboard.launcher.board

import com.handboard.launcher.board.BoardDragRules.Aim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Making room while a tile is dragged. Cells are 100 x 120, tiles 60 x 64, six other tiles in the leaf. */
class BoardDragRulesTest {
    private fun aim(x: Float, y: Float, gap: Int = -1, count: Int = 6) = BoardDragRules.aim(x, y, 100f, 120f, 60f, 64f, count, gap)

    @Test
    fun theMiddleOfATileMakesAFolder() {
        assertEquals(Aim(1, -1), aim(130f, 30f))
        assertEquals(Aim(4, -1), aim(30f, 150f))
    }

    @Test
    fun besideATileOpensAPlace() {
        assertEquals(Aim(-1, 1), aim(105f, 30f))
        assertEquals(Aim(-1, 2), aim(180f, 30f))
        assertEquals(Aim(-1, 6), aim(350f, 400f))           // below the last tile
        assertEquals(Aim(-1, 0), aim(50f, 50f, count = 0))   // an empty page
    }

    @Test
    fun theOpenPlaceStaysAndTheOthersAreCountedAroundIt() {
        assertEquals(Aim(-1, 2), aim(230f, 30f, gap = 2))
        assertEquals(Aim(2, -1), aim(330f, 30f, gap = 2))    // the third tile is shown in the fourth place
        assertEquals(listOf(0, 1, 3, 4), (0..3).map { BoardDragRules.slot(it, 2) })
        assertEquals(listOf(0, 1, 2), (0..2).map { BoardDragRules.slot(it, -1) })
    }

    @Test
    fun whatIsShownIsWhatTheDropGives() {
        val others = listOf("a", "b", "c", "d", "e")
        for (gap in 0..5) {
            val shown = arrayOfNulls<String>(6); shown[gap] = "X"
            others.forEachIndexed { i, o -> shown[BoardDragRules.slot(i, gap)] = o }
            assertEquals(others.toMutableList().apply { add(gap, "X") }, shown.toList())
        }
    }

    @Test
    fun tilesGlideWithoutPassingTheirPlace() {
        var x = 0f
        repeat(40) { val n = BoardDragRules.glide(x, 100f, 1 / 60f); assertTrue(n in x..100f); x = n }
        assertTrue(x > 99f)
    }
}

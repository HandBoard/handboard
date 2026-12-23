package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D37: BoardIconShape masks stay in the tile, have even areas, and the default is the current look. */
class BoardIconShapeTest {

    private val masks = listOf(
        BoardIconShape.Shape.SQUARE,
        BoardIconShape.Shape.ROUNDED,
        BoardIconShape.Shape.SQUIRCLE,
        BoardIconShape.Shape.CIRCLE
    )

    @Test
    fun masksStayInsideTileAtEverySize() {
        for (size in listOf(24, 48, 96, 192, 512)) {
            for (shape in masks) {
                val pts = BoardIconShape.outline(shape)
                assertTrue("empty outline for ${shape.id}", pts.isNotEmpty())
                assertEquals(0, pts.size % 2)
                var i = 0
                while (i < pts.size) {
                    val x = pts[i] * size
                    val y = pts[i + 1] * size
                    assertTrue("x outside tile for ${shape.id} at $size", x >= 0.0 && x <= size.toDouble())
                    assertTrue("y outside tile for ${shape.id} at $size", y >= 0.0 && y <= size.toDouble())
                    i += 2
                }
            }
        }
    }

    @Test
    fun normalisedAreasDifferByLessThanTenPercent() {
        val areas = masks.map { BoardIconShape.area(BoardIconShape.outline(it)) }
        val hi = areas.maxOrNull() ?: 0.0
        val lo = areas.minOrNull() ?: 0.0
        assertTrue("areas $areas", hi > 0.0)
        assertTrue("areas $areas", (hi - lo) / hi < 0.10)
    }

    @Test
    fun defaultDrawsTheCurrentLook() {
        assertEquals(BoardIconShape.Shape.THEME, BoardIconShape.parse(null))
        assertTrue(BoardIconShape.drawsCurrent(null))
        assertTrue(BoardIconShape.drawsCurrent(""))
        assertEquals(0, BoardIconShape.outline(BoardIconShape.Shape.THEME).size)
    }

    @Test
    fun oldSavedFormsReadAsTheDefault() {
        assertEquals(BoardIconShape.Shape.THEME, BoardIconShape.parse("0"))
        assertEquals(BoardIconShape.Shape.THEME, BoardIconShape.parse("Adaptive"))
        assertEquals(BoardIconShape.Shape.THEME, BoardIconShape.parse("Theme's own"))
        assertEquals(BoardIconShape.Shape.THEME, BoardIconShape.parse("nonsense"))
        assertTrue(BoardIconShape.drawsCurrent("nonsense"))
    }

    @Test
    fun savedChoicesAreRead() {
        assertEquals(BoardIconShape.Shape.SQUARE, BoardIconShape.parse("square"))
        assertEquals(BoardIconShape.Shape.CIRCLE, BoardIconShape.parse("  Circle "))
        assertEquals(BoardIconShape.Shape.SQUIRCLE, BoardIconShape.parse("squircle"))
        assertFalse(BoardIconShape.drawsCurrent("circle"))
    }

    @Test
    fun optionsListEachShapeOnce() {
        val ids = BoardIconShape.options().map { it.first }
        assertEquals(ids.distinct(), ids)
        assertTrue(ids.containsAll(BoardIconShape.Shape.values().map { it.id }))
    }
}

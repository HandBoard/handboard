package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, Folders. */
class BoardFolderStyleTest {
    @Test
    fun theUsualPreviewIsTwoByTwo() {
        val m = BoardFolderStyle.minis(null, 9, BoardFolderStyle.FULL_SCALE)
        assertEquals(4, m.size); assertEquals(0.15f, m[0].x, 0.002f); assertEquals(0.322f, m[0].size, 0.001f); assertEquals(0.528f, m[3].x, 0.002f)
        assertEquals(m, BoardFolderStyle.minis("something else", 9, BoardFolderStyle.FULL_SCALE))
        assertEquals(0.339f, BoardFolderStyle.minis(null, 3, 80)[2].x, 0.002f)                 // a third app stands in the middle
    }

    @Test
    fun everyPreviewStaysOnTheTile() {
        for (style in BoardFolderStyle.PREVIEWS) for (n in 0..12) for (scale in 50..100 step 10)
            for (m in BoardFolderStyle.minis(style, n, scale)) assertTrue("$style $n $scale $m", m.x >= 0f && m.y >= 0f && m.x + m.size <= 1f && m.y + m.size <= 1f)
        assertEquals(BoardFolderStyle.PREVIEWS.size, BoardFolderStyle.PREVIEWS.map { BoardFolderStyle.minis(it, 4, 80) }.toSet().size)
    }

    @Test
    fun theBackgroundHasAShapeOrNone() {
        assertNull(BoardFolderStyle.shape("None")); assertEquals(BoardIconShape.Shape.THEME, BoardFolderStyle.shape(null)); assertEquals(BoardIconShape.Shape.CIRCLE, BoardFolderStyle.shape("Circle"))
        assertEquals(255, BoardFolderStyle.alpha(0)); assertEquals(0, BoardFolderStyle.alpha(100)); assertEquals(0, BoardFolderStyle.alpha(400))
    }

    @Test
    fun theWindowFitsTheScreen() {
        assertEquals(BoardFolderStyle.Window(), BoardFolderStyle.window(4, 100, true, null, true))
        assertEquals(4, BoardFolderStyle.columns(9, 4, 7)); assertEquals(2, BoardFolderStyle.columns(1, 4, 7)); assertEquals(3, BoardFolderStyle.columns(9, 6, 3)); assertEquals(2, BoardFolderStyle.columns(9, 6, 0))
    }
}

package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D55: BoardFontScale correctly scales text sizes. */
class BoardFontScaleTest {

    @Test
    fun normalFontScaleReturnsBaseSize() {
        val baseSize = 14f
        val scale = 1.0f
        val scaledSize = BoardFontScale.scaled(baseSize, scale)
        assertEquals(baseSize, scaledSize, 0.001f)
    }

    @Test
    fun fontScale200PercentDoublesTheSize() {
        val baseSize = 14f
        val scale = 2.0f
        val scaledSize = BoardFontScale.scaled(baseSize, scale)
        // At 200% font scale, the drawn size is twice the base size
        val expectedSize = baseSize * 2f
        assertEquals(expectedSize, scaledSize, 0.001f)
    }

    @Test
    fun fontScale150PercentReturns1_5xSize() {
        val baseSize = 14f
        val scale = 1.5f
        val scaledSize = BoardFontScale.scaled(baseSize, scale)
        // At 150% font scale, the drawn size is 1.5 times the base size
        val expectedSize = baseSize * 1.5f
        assertEquals(expectedSize, scaledSize, 0.001f)
    }

    @Test
    fun scaledSizeIsAlwaysAtLeastBaseSize() {
        val baseSize = 14f
        for (scale in listOf(1.0f, 1.5f, 2.0f, 3.0f)) {
            val scaledSize = BoardFontScale.scaled(baseSize, scale)
            assertTrue("Scaled size $scaledSize should be >= base size $baseSize", scaledSize >= baseSize)
        }
    }

    @Test
    fun scaledSizeGrowsWithFontScale() {
        val baseSize = 14f
        val scale1 = 1.0f
        val scale2 = 2.0f
        val scaledSize1 = BoardFontScale.scaled(baseSize, scale1)
        val scaledSize2 = BoardFontScale.scaled(baseSize, scale2)
        assertTrue("Scaled size at 200% ($scaledSize2) should be > scaled size at 100% ($scaledSize1)", scaledSize2 > scaledSize1)
    }
}

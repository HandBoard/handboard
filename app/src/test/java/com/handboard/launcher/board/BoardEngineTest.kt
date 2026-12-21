package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pins the Kotlin engine port to the reference the layout spec outputs:
 * the 10 spec test vectors plus the device vector 1006x601 @ nav 32.
 */
class BoardEngineTest {

    private data class Expect(
        val name: String, val w: Int, val h: Int, val nav: Int,
        val shelf: String, val margin: String, val leaves: Int, val band: Int,
        val t: Int, val th: Int, val l: Int, val g: Int, val rg: Int,
        val spine: Double, val leafH: Int, val top: Int, val leafXs: List<Int>
    )

    private val vectors = listOf(
        Expect("800x1280", 800, 1280, 24, "bottom", "below", 2, 4, 68, 72, 388, 24, 24, 24.0, 576, 58, listOf(0, 412)),
        Expect("1280x800", 1280, 800, 24, "bottom", "full", 2, 0, 68, 72, 412, 32, 32, 22.0, 608, 52, listOf(434, 868)),
        Expect("1600x900", 1600, 900, 24, "bottom", "full", 3, 0, 64, 68, 380, 24, 40, 26.666666666666668, 620, 96, listOf(407, 813, 1220)),
        Expect("1920x1200", 1920, 1200, 24, "bottom", "full", 3, 0, 68, 72, 440, 40, 48, 40.0, 672, 220, listOf(500, 980, 1460)),
        Expect("2560x1600", 2560, 1600, 24, "bottom", "full", 3, 0, 68, 72, 440, 40, 48, 40.0, 672, 420, listOf(820, 1300, 1780)),
        Expect("1024x768", 1024, 768, 24, "bottom", "half", 2, 0, 68, 72, 392, 24, 24, 28.0, 576, 52, listOf(212, 632)),
        Expect("768x1024", 768, 1024, 24, "bottom", "below", 2, 2, 64, 68, 372, 24, 24, 24.0, 556, 64, listOf(0, 396)),
        Expect("600x960", 600, 960, 24, "bottom", "half", 1, 0, 68, 72, 388, 24, 48, 0.0, 672, 100, listOf(212)),
        Expect("412x915", 412, 915, 24, "bottom", "over", 1, 0, 68, 72, 412, 32, 40, 0.0, 640, 93, listOf(0)),
        Expect("1366x1024", 1366, 1024, 24, "bottom", "full", 2, 0, 68, 72, 440, 40, 48, 23.0, 672, 132, listOf(463, 926)),
        Expect("DEVICE 1006x601", 1006, 601, 32, "rail", "over", 2, 0, 56, 60, 436, 44, 24, 22.0, 516, 45, listOf(112, 570)),
    )

    @Test
    fun matchesReferenceVectors() {
        for (v in vectors) {
            val r = BoardEngine.layout(v.w, v.h, v.nav)
            assertEquals("${v.name} shelf", v.shelf, r.shelf)
            assertEquals("${v.name} margin", v.margin, r.margin)
            assertEquals("${v.name} leaves", v.leaves, r.leaves)
            assertEquals("${v.name} bandRows", v.band, r.bandRows)
            assertEquals("${v.name} tileW", v.t, r.t)
            assertEquals("${v.name} tileH", v.th, r.th)
            assertEquals("${v.name} L", v.l, r.L)
            assertEquals("${v.name} gutter", v.g, r.g)
            assertEquals("${v.name} rowGap", v.rg, r.rg)
            assertEquals("${v.name} leafH", v.leafH, r.leafH)
            assertEquals("${v.name} top", v.top, r.top)
            assertTrue("${v.name} spine ${r.spine} != ${v.spine}", abs(r.spine - v.spine) < 1e-9)
            assertEquals("${v.name} leafXs", v.leafXs, r.leafXs.map { it.roundToInt() })
        }
    }
}

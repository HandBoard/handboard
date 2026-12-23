package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Look and feel: Accent colour, Font, Text size. */
class BoardLookFeelTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()

    private fun lin(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }

    private fun lum(c: Int): Double =
        0.2126 * lin((c shr 16) and 0xFF) + 0.7152 * lin((c shr 8) and 0xFF) + 0.0722 * lin(c and 0xFF)

    private val ratio: (Int, Int) -> Double = { a, b ->
        val la = lum(a); val lb = lum(b)
        (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun defaultsChangeNothing() {
        assertEquals(BoardLookFeel.Look(), BoardLookFeel.look(emptyMap<String, Any?>()))
        assertTrue(BoardLookFeel.isDefault(BoardLookFeel.look(emptyMap<String, Any?>())))
        assertEquals(0xFF123456.toInt(), BoardLookFeel.title(0xFF123456.toInt(), null, white, ratio))
        assertEquals(14f, BoardLookFeel.textSize(14f, 1f, 5f), 0f)
        assertNull(BoardLookFeel.fontFor(null, BoardLookFeel.Look()))
        assertEquals("Light", BoardLookFeel.fontFor("Light", BoardLookFeel.Look()))
    }

    @Test
    fun oldSavedPrefsLoadAsTodaysLook() {
        val old = mapOf<String, Any?>(
            "set:accent" to "#0000D4",
            "set:fontFamily" to "pixel",
            "set:fontScale" to 100,
            "set:homeLabelFont" to "Black",
            "set:homeLabelSize" to "Large",
            "order" to "a:com.example.clock"
        )
        val look = BoardLookFeel.look(old)
        assertTrue(BoardLookFeel.isDefault(look))
        BoardLookFeel.load(old)
        assertEquals(BoardLookFeel.Look(), BoardLookFeel.now)
    }

    @Test
    fun accentMapsAndFallsBack() {
        assertEquals(0xFFD40000.toInt(), BoardLookFeel.accent("#D40000"))
        assertEquals(0xFFD40000.toInt(), BoardLookFeel.accent(" #d40000 "))
        assertEquals(0xFFD40000.toInt(), BoardLookFeel.accent("#80D40000"))
        assertEquals(black, BoardLookFeel.accent("#000000"))
        assertNull(BoardLookFeel.accent("#0000D4"))
        assertNull(BoardLookFeel.accent("#ff0000d4"))
        assertNull(BoardLookFeel.accent("red"))
        assertNull(BoardLookFeel.accent("#12"))
        assertNull(BoardLookFeel.accent("#GG0000"))
        assertNull(BoardLookFeel.accent("#-12345"))
        assertNull(BoardLookFeel.accent(5))
        assertNull(BoardLookFeel.accent(null))
    }

    @Test
    fun fontMapsAndFallsBack() {
        assertEquals("Black", BoardLookFeel.font("black"))
        assertEquals("Condensed", BoardLookFeel.font("Condensed"))
        assertEquals("System", BoardLookFeel.font(" System "))
        assertNull(BoardLookFeel.font("pixel"))
        assertNull(BoardLookFeel.font("Comic"))
        assertNull(BoardLookFeel.font(7))
        assertNull(BoardLookFeel.font(null))
        assertEquals("Black", BoardLookFeel.fontFor(null, BoardLookFeel.Look(font = "Black")))
        assertEquals("Light", BoardLookFeel.fontFor("Light", BoardLookFeel.Look(font = "Black")))
    }

    @Test
    fun fontListHoldsEachChoiceOnce() {
        val names = BoardLookFeel.fonts().map { it.first }
        for (f in listOf("System", "pixel", "Condensed", "Medium", "Light", "Black")) {
            assertEquals(1, names.count { it == f })
        }
        BoardLookFeel.fonts().forEach { assertEquals(it.first, it.second) }
    }

    @Test
    fun textScaleMapsAndFallsBack() {
        assertEquals(1.5f, BoardLookFeel.scale(150), 0.0001f)
        assertEquals(0.8f, BoardLookFeel.scale("80"), 0.0001f)
        assertEquals(1.2f, BoardLookFeel.scale(120.0), 0.0001f)
        assertEquals(1f, BoardLookFeel.scale(100), 0f)
        assertEquals(1f, BoardLookFeel.scale(79), 0f)
        assertEquals(1f, BoardLookFeel.scale(151), 0f)
        assertEquals(1f, BoardLookFeel.scale("big"), 0f)
        assertEquals(1f, BoardLookFeel.scale(true), 0f)
        assertEquals(1f, BoardLookFeel.scale(null), 0f)
    }

    @Test
    fun textSizeGrowsWithinRoomAndNeverBelowToday() {
        assertEquals(15f, BoardLookFeel.textSize(10f, 1.5f, 100f), 0.0001f)
        assertEquals(12f, BoardLookFeel.textSize(10f, 1.5f, 12f), 0.0001f)
        assertEquals(10f, BoardLookFeel.textSize(10f, 1.5f, 8f), 0.0001f)
        assertEquals(8f, BoardLookFeel.textSize(10f, 0.8f, 1f), 0.0001f)
        assertEquals(10f, BoardLookFeel.room(24f, 2), 0.0001f)
        assertEquals(20f, BoardLookFeel.room(24f, 0), 0.0001f)
    }

    @Test
    fun accentTitleIsReadable() {
        val darkRed = 0xFFB00000.toInt()
        assertEquals(darkRed, BoardLookFeel.title(black, darkRed, white, ratio))

        val yellow = 0xFFFFFF00.toInt()
        val c = BoardLookFeel.title(black, yellow, white, ratio)
        assertTrue(ratio(c, white) >= BoardLookFeel.MIN_CONTRAST)
        assertTrue(c != black)
        assertEquals((c shr 16) and 0xFF, (c shr 8) and 0xFF)
        assertEquals(0, c and 0xFF)

        val w = BoardLookFeel.title(black, white, white, ratio)
        assertTrue(ratio(w, white) >= BoardLookFeel.MIN_CONTRAST)

        val pale = 0xFFEEEEEE.toInt()
        assertEquals(pale, BoardLookFeel.title(pale, white, white, ratio))
    }

    @Test
    fun mixEnds() {
        assertEquals(0xFFD40000.toInt(), BoardLookFeel.mix(0xFFD40000.toInt(), black, 0f))
        assertEquals(black, BoardLookFeel.mix(0xFFD40000.toInt(), black, 1f))
    }
}

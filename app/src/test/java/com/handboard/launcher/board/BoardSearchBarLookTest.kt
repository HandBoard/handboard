package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, Home screen, Search bar style: Shape, Colour, Transparency. */
class BoardSearchBarLookTest {
    private fun row(key: String) = BoardSettingsSpec.ROWS.first { it.key == key }

    @Test
    fun eachRowExistsOnceAndKeysMatch() {
        for (key in listOf("sbStyle", "sbColor", "sbAlpha", "sbLogo", "sbVoice", "sbWeather", "sbShadow", "sbPlace")) {
            assertEquals(1, BoardSettingsSpec.ROWS.count { it.key == key })
        }
        assertEquals("set:sbStyle", BoardSearchBarLook.SHAPE_KEY)
        assertEquals("set:sbColor", BoardSearchBarLook.COLOR_KEY)
        assertEquals("set:sbAlpha", BoardSearchBarLook.ALPHA_KEY)
        assertEquals(listOf("Rounded", "Square", "Pill", "Pixel box"), BoardSearchBarLook.shapes().map { it.first })
        assertEquals(BoardSearchBarLook.shapes(), row("sbStyle").opts)
    }

    @Test
    fun theDefaultsAndOldSavedDataKeepTodaysLook() {
        val plain = BoardSearchBarLook.Look()
        assertEquals(BoardSearchBarLook.Shape.PIXEL_BOX, plain.shape); assertNull(plain.color); assertEquals(0, plain.transparency)
        assertEquals(plain, BoardSearchBarLook.look(emptyMap<String, Any?>()))
        val old = mapOf<String, Any?>("pins" to "com.a,com.b", "order" to "a:com.a|f:Work",
            "folders" to "{\"Work\":[\"com.c\"]}", "theme" to "Board", "set:dockShow" to true,
            "set:drLabelSize" to "Medium", "set:sbPlace" to "None")
        assertEquals(plain, BoardSearchBarLook.look(old))
        val defaults = BoardSearchBarLook.look(mapOf(BoardSearchBarLook.SHAPE_KEY to row("sbStyle").def,
            BoardSearchBarLook.COLOR_KEY to row("sbColor").def, BoardSearchBarLook.ALPHA_KEY to row("sbAlpha").def))
        assertEquals(plain, defaults); assertTrue(BoardSearchBarLook.isDefault(defaults))
        assertTrue(BoardSearchBarLook.keepsTodayInk(plain))
        assertEquals(255, BoardSearchBarLook.alpha(0))
        assertEquals(0xFF112233.toInt(), BoardSearchBarLook.fill(plain, 0xFF112233.toInt()))
        assertEquals(0xFF112233.toInt(), BoardSearchBarLook.over(0xFF112233.toInt(), 0xFF0000FF.toInt()))
        val ratio: (Int, Int) -> Double = { a, b -> Math.abs(a - b).toDouble() }
        assertEquals(7, BoardSearchBarLook.ink(plain, 10, 7, 0, 100, ratio))
    }

    @Test
    fun unknownValuesFallBackToTheDefault() {
        val plain = BoardSearchBarLook.Look()
        assertEquals(plain, BoardSearchBarLook.look(mapOf(BoardSearchBarLook.SHAPE_KEY to "Comic",
            BoardSearchBarLook.COLOR_KEY to "red", BoardSearchBarLook.ALPHA_KEY to "lots")))
        assertEquals(plain, BoardSearchBarLook.look(mapOf(BoardSearchBarLook.SHAPE_KEY to 3,
            BoardSearchBarLook.COLOR_KEY to 5, BoardSearchBarLook.ALPHA_KEY to true)))
        assertEquals(BoardSearchBarLook.Shape.PIXEL_BOX, BoardSearchBarLook.shape(null))
        assertNull(BoardSearchBarLook.color(null)); assertNull(BoardSearchBarLook.color("#12"))
        assertNull(BoardSearchBarLook.color(" #ffffff ")); assertNull(BoardSearchBarLook.color("#FFFFFFFF"))
        assertEquals(0, BoardSearchBarLook.transparency(150)); assertEquals(0, BoardSearchBarLook.transparency(-3))
        assertEquals(0, BoardSearchBarLook.transparency(null)); assertEquals(0, BoardSearchBarLook.transparency("x"))
    }

    @Test
    fun eachValueMapsToItsEffect() {
        val s = BoardSearchBarLook.look(mapOf(BoardSearchBarLook.SHAPE_KEY to " pill ",
            BoardSearchBarLook.COLOR_KEY to "#D40000", BoardSearchBarLook.ALPHA_KEY to 40))
        assertEquals(BoardSearchBarLook.Shape.PILL, s.shape); assertEquals(0xFFD40000.toInt(), s.color); assertEquals(40, s.transparency)
        assertFalse(BoardSearchBarLook.isDefault(s)); assertFalse(BoardSearchBarLook.keepsTodayInk(s))
        assertEquals(BoardSearchBarLook.Shape.ROUNDED, BoardSearchBarLook.shape("Rounded"))
        assertEquals(BoardSearchBarLook.Shape.SQUARE, BoardSearchBarLook.shape("SQUARE"))
        assertEquals(0xFF000000.toInt(), BoardSearchBarLook.color("#000000"))
        assertEquals(55, BoardSearchBarLook.transparency("55")); assertEquals(40, BoardSearchBarLook.transparency(40L))
        assertEquals(0, BoardSearchBarLook.alpha(100)); assertEquals(153, BoardSearchBarLook.alpha(40)); assertEquals(128, BoardSearchBarLook.alpha(50))
        assertEquals(0x99D40000.toInt(), BoardSearchBarLook.fill(s, 7))
        assertEquals(0x00112233, BoardSearchBarLook.fill(BoardSearchBarLook.Look(transparency = 100), 0xFF112233.toInt()))
        assertEquals(0xFF80007F.toInt(), BoardSearchBarLook.over(0x80FF0000.toInt(), 0xFF0000FF.toInt()))
        assertEquals(0xFF0000FF.toInt(), BoardSearchBarLook.over(0x00FF0000, 0xFF0000FF.toInt()))
        assertEquals(16f, BoardSearchBarLook.radius(BoardSearchBarLook.Shape.ROUNDED, 48f, 2f), 0.001f)
        assertEquals(24f, BoardSearchBarLook.radius(BoardSearchBarLook.Shape.PILL, 48f, 2f), 0.001f)
        assertEquals(0f, BoardSearchBarLook.radius(BoardSearchBarLook.Shape.SQUARE, 48f, 2f), 0.001f)
        assertEquals(0f, BoardSearchBarLook.radius(BoardSearchBarLook.Shape.PIXEL_BOX, 48f, 2f), 0.001f)
        assertEquals(4f, BoardSearchBarLook.stroke(BoardSearchBarLook.Shape.PIXEL_BOX, 2f), 0.001f)
        assertEquals(2f, BoardSearchBarLook.stroke(BoardSearchBarLook.Shape.PILL, 2f), 0.001f)
        val ratio: (Int, Int) -> Double = { a, b -> Math.abs(a - b).toDouble() }
        assertEquals(100, BoardSearchBarLook.ink(BoardSearchBarLook.Look(color = 0xFFD40000.toInt()), 10, 7, 0, 100, ratio))
        assertEquals(0, BoardSearchBarLook.ink(BoardSearchBarLook.Look(transparency = 40), 90, 7, 0, 100, ratio))
        assertEquals(7, BoardSearchBarLook.ink(BoardSearchBarLook.Look(shape = BoardSearchBarLook.Shape.PILL), 10, 7, 0, 100, ratio))
    }
}

package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, Dock, Icons: Show labels, Label colour, Label font. */
class BoardDockLabelsTest {
    private fun row(key: String) = BoardSettingsSpec.ROWS.first { it.key == key }

    @Test
    fun eachRowExistsOnceAndKeysMatch() {
        for (key in listOf("dockLabel", "dockLabelColor", "dockLabelFont", "dockMargin", "dockPad", "dockGap")) {
            assertEquals(1, BoardSettingsSpec.ROWS.count { it.key == key })
        }
        assertEquals("set:dockLabel", BoardDockLabels.SHOW_KEY)
        assertEquals("set:dockLabelColor", BoardDockLabels.COLOR_KEY)
        assertEquals("set:dockLabelFont", BoardDockLabels.FONT_KEY)
        assertEquals(listOf("System", "pixel", "Condensed", "Medium", "Light", "Black"),
            BoardDockLabels.fonts().map { it.first })
        assertEquals(BoardDockLabels.fonts(), row("dockLabelFont").opts)
    }

    @Test
    fun theDefaultsAndOldSavedDataKeepTodaysDock() {
        val plain = BoardDockLabels.Look()
        assertFalse(plain.shown); assertNull(plain.color); assertNull(plain.font)
        assertEquals(plain, BoardDockLabels.look(emptyMap<String, Any?>()))
        val old = mapOf<String, Any?>("pins" to "com.a,com.b", "order" to "a:com.a|f:Work",
            "folders" to "{\"Work\":[\"com.c\"]}", "theme" to "Board", "set:dockBgOn" to true,
            "set:dockShow" to true, "set:dockPages" to 1)
        assertEquals(plain, BoardDockLabels.look(old))
        val defaults = BoardDockLabels.look(mapOf(BoardDockLabels.SHOW_KEY to row("dockLabel").def,
            BoardDockLabels.COLOR_KEY to row("dockLabelColor").def, BoardDockLabels.FONT_KEY to row("dockLabelFont").def))
        assertEquals(plain, defaults); assertTrue(BoardDockLabels.isDefault(defaults))
        assertEquals(48f, BoardDockLabels.icon(48f, 36f, 0f), 0.001f)
        assertEquals(7, BoardDockLabels.ink(null, 7))
    }

    @Test
    fun unknownValuesFallBackToTheDefault() {
        val plain = BoardDockLabels.Look()
        assertEquals(plain, BoardDockLabels.look(mapOf(BoardDockLabels.SHOW_KEY to "maybe",
            BoardDockLabels.COLOR_KEY to "red", BoardDockLabels.FONT_KEY to "Comic")))
        assertEquals(plain, BoardDockLabels.look(mapOf(BoardDockLabels.SHOW_KEY to 3,
            BoardDockLabels.COLOR_KEY to 5, BoardDockLabels.FONT_KEY to 7)))
        assertNull(BoardDockLabels.font(null)); assertNull(BoardDockLabels.font(""))
        assertNull(BoardDockLabels.font("pixel")); assertNull(BoardDockLabels.font(" PIXEL "))
    }

    @Test
    fun eachValueMapsToItsEffect() {
        val s = BoardDockLabels.look(mapOf(BoardDockLabels.SHOW_KEY to true,
            BoardDockLabels.COLOR_KEY to "#D40000", BoardDockLabels.FONT_KEY to "condensed"))
        assertTrue(s.shown); assertEquals(0xFFD40000.toInt(), s.color); assertEquals("Condensed", s.font)
        assertFalse(BoardDockLabels.isDefault(s))
        assertTrue(BoardDockLabels.look(mapOf(BoardDockLabels.SHOW_KEY to " TRUE ")).shown)
        assertEquals("Black", BoardDockLabels.font(" Black ")); assertEquals("System", BoardDockLabels.font("System"))
        assertEquals(0xFFD40000.toInt(), BoardDockLabels.ink(0xFFD40000.toInt(), 7))
        assertEquals(48f, BoardDockLabels.labelled(48f, 80f, 16f, 4f), 0.01f)
        assertEquals(36f, BoardDockLabels.labelled(48f, 56f, 16f, 4f), 0.01f)
        assertEquals(28.8f, BoardDockLabels.labelled(48f, 40f, 16f, 4f), 0.01f)
        assertEquals(16f, BoardDockLabels.textSize(16f, 80f, 48f, 4f), 0.01f)
        assertEquals(7.2f, BoardDockLabels.textSize(16f, 40f, 48f, 4f), 0.01f)
        assertEquals(0f, BoardDockLabels.textSize(16f, 20f, 48f, 4f), 0.01f)
        assertEquals(42f, BoardDockLabels.icon(48f, 36f, 0.5f), 0.001f)
        assertEquals(36f, BoardDockLabels.icon(48f, 36f, 1f), 0.001f)
        val ratio: (Int, Int) -> Double = { a, b -> Math.abs(a - b).toDouble() }
        assertEquals(20, BoardDockLabels.backing(10, 20, 0, 100, ratio))
        assertEquals(100, BoardDockLabels.backing(10, 12, 0, 100, ratio))
        assertEquals(0, BoardDockLabels.backing(90, 88, 0, 100, ratio))
    }
}

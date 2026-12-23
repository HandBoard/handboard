package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, App drawer, Icon layout, Labels. */
class BoardDrawerLabelStyleTest {
    private fun row(key: String) = BoardSettingsSpec.ROWS.first { it.key == key }

    @Test
    fun eachRowExistsOnceAndOffersItsOwnChoices() {
        for (key in listOf("drLabelSize", "drLabelLines", "drLabelColor", "drLabelFont", "drLabelShadow", "drLabelBg")) {
            assertEquals(1, BoardSettingsSpec.ROWS.count { it.key == key })
        }
        assertEquals(BoardDrawerLabelStyle.sizes(), row("drLabelSize").opts)
        assertEquals(BoardDrawerLabelStyle.backgrounds(), row("drLabelBg").opts)
        val scales = row("drLabelSize").opts.map { BoardDrawerLabelStyle.scale(it.first) }
        assertEquals(scales.size, scales.toSet().size)
        val bgs = row("drLabelBg").opts.map { BoardDrawerLabelStyle.background(it.first) }
        assertEquals(bgs.size, bgs.toSet().size)
        assertEquals("set:drLabelSize", BoardDrawerLabelStyle.SIZE_KEY); assertEquals("set:drLabelLines", BoardDrawerLabelStyle.LINES_KEY)
        assertEquals("set:drLabelColor", BoardDrawerLabelStyle.COLOR_KEY); assertEquals("set:drLabelBg", BoardDrawerLabelStyle.BG_KEY)
    }

    @Test
    fun theDefaultsAndOldSavedValuesKeepTodaysLook() {
        val plain = BoardDrawerLabelStyle.Look()
        assertEquals(1f, plain.scale, 0f); assertNull(plain.lines); assertNull(plain.color)
        assertEquals(BoardDrawerLabelStyle.Background.NONE, plain.background)
        assertEquals(plain, BoardDrawerLabelStyle.look(null, null, null, null))
        val defaults = BoardDrawerLabelStyle.look(row("drLabelSize").def as String, (row("drLabelLines").def as Number).toInt(),
            row("drLabelColor").def as String, row("drLabelBg").def as String)
        assertEquals(plain, defaults); assertTrue(BoardDrawerLabelStyle.isDefault(defaults))
        assertEquals(plain, BoardDrawerLabelStyle.look("Huge", 7, "red", "Cloud"))
        assertEquals(plain, BoardDrawerLabelStyle.look("", 0, "", ""))
        assertEquals(2, BoardDrawerLabelStyle.lines(null, 2)); assertEquals(1, BoardDrawerLabelStyle.lines(2, 1))
        assertEquals(2, BoardDrawerLabelStyle.lines(0, 2)); assertEquals(2, BoardDrawerLabelStyle.lines(9, 2))
        assertNull(BoardDrawerLabelStyle.color("#000000")); assertNull(BoardDrawerLabelStyle.color("#FF000000"))
        assertEquals(7, BoardDrawerLabelStyle.ink(null, BoardDrawerLabelStyle.Background.NONE, 7, 9))
        assertEquals(BoardDrawerLabelStyle.LARGE_SCALE, BoardDrawerLabelStyle.scale(" large "), 0f)
        assertEquals(BoardDrawerLabelStyle.Background.BOX, BoardDrawerLabelStyle.background(" box"))
        assertEquals(0xFFDD0806.toInt(), BoardDrawerLabelStyle.color("#dd0806"))
    }

    @Test
    fun eachValueMapsToItsEffect() {
        assertEquals(BoardDrawerLabelStyle.SMALL_SCALE, BoardDrawerLabelStyle.scale("Small"), 0f)
        assertEquals(1f, BoardDrawerLabelStyle.scale("Medium"), 0f)
        assertTrue(BoardDrawerLabelStyle.scale("Small") < 1f && BoardDrawerLabelStyle.scale("Large") > 1f)
        assertEquals(1, BoardDrawerLabelStyle.lines(1, 2))
        assertEquals(0xFFDD0806.toInt(), BoardDrawerLabelStyle.color("#DD0806"))
        assertEquals(0x80FF0000.toInt(), BoardDrawerLabelStyle.color("#80FF0000"))
        assertNull(BoardDrawerLabelStyle.color("#12345")); assertNull(BoardDrawerLabelStyle.color("DD0806"))
        assertNull(BoardDrawerLabelStyle.color("#GG0000")); assertNull(BoardDrawerLabelStyle.color("#"))
        assertEquals(BoardDrawerLabelStyle.Background.PILL, BoardDrawerLabelStyle.background("Pill"))
        assertEquals(BoardDrawerLabelStyle.Background.BOX, BoardDrawerLabelStyle.background("Box"))
        assertEquals(10f, BoardDrawerLabelStyle.radius(BoardDrawerLabelStyle.Background.PILL, 20f), 0f)
        assertEquals(0f, BoardDrawerLabelStyle.radius(BoardDrawerLabelStyle.Background.BOX, 20f), 0f)
        assertEquals(0f, BoardDrawerLabelStyle.radius(BoardDrawerLabelStyle.Background.NONE, 20f), 0f)
        val red = 0xFFDD0806.toInt()
        assertEquals(9, BoardDrawerLabelStyle.ink(null, BoardDrawerLabelStyle.Background.BOX, 7, 9))
        assertEquals(red, BoardDrawerLabelStyle.ink(red, BoardDrawerLabelStyle.Background.BOX, 7, 9))
        assertEquals(red, BoardDrawerLabelStyle.ink(red, BoardDrawerLabelStyle.Background.NONE, 7, 9))
        val look = BoardDrawerLabelStyle.look("Large", 1, "#DD0806", "Pill")
        assertFalse(BoardDrawerLabelStyle.isDefault(look))
        assertEquals(BoardDrawerLabelStyle.LARGE_SCALE, look.scale, 0f); assertEquals(1, look.lines)
        assertEquals(red, look.color); assertEquals(BoardDrawerLabelStyle.Background.PILL, look.background)
    }
}

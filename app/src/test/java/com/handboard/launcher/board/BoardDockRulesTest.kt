package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, Dock, Dock: Show dock, Pages, Infinite scroll. */
class BoardDockRulesTest {
    private fun row(key: String) = BoardSettingsSpec.ROWS.first { it.key == key }

    @Test
    fun eachRowExistsOnceAndKeysMatch() {
        for (key in listOf("dockShow", "dockPos", "dockPages", "dockInfinite", "dockDivider", "dockRecent")) {
            assertEquals(1, BoardSettingsSpec.ROWS.count { it.key == key })
        }
        assertEquals("set:dockShow", BoardDockRules.SHOW_KEY)
        assertEquals("set:dockPages", BoardDockRules.PAGES_KEY)
        assertEquals("set:dockInfinite", BoardDockRules.INFINITE_KEY)
        assertEquals(1, BoardDockRules.MIN_PAGES); assertEquals(5, BoardDockRules.MAX_PAGES)
    }

    @Test
    fun theDefaultsAndOldSavedDataKeepTodaysDock() {
        val plain = BoardDockRules.Setup()
        assertTrue(plain.shown); assertEquals(1, plain.pages); assertFalse(plain.infinite)
        assertEquals(plain, BoardDockRules.setup(emptyMap<String, Any?>()))
        val old = mapOf<String, Any?>("pins" to "com.a,com.b", "order" to "a:com.a|f:Work",
            "folders" to "{\"Work\":[\"com.c\"]}", "theme" to "Board", "set:dockBgOn" to true)
        assertEquals(plain, BoardDockRules.setup(old))
        val defaults = BoardDockRules.setup(mapOf(BoardDockRules.SHOW_KEY to row("dockShow").def,
            BoardDockRules.PAGES_KEY to row("dockPages").def, BoardDockRules.INFINITE_KEY to row("dockInfinite").def))
        assertEquals(plain, defaults); assertTrue(BoardDockRules.isDefault(defaults))
        assertFalse(BoardDockRules.showsIndicator(1))
        assertEquals(0 until 4, BoardDockRules.slice(4, 5, 0))
        assertEquals(0 until 5, BoardDockRules.slice(7, 5, 0))
        assertEquals(0, BoardDockRules.turn(0, 1, 1, false)); assertEquals(0, BoardDockRules.turn(0, 1, 1, true))
        assertEquals(0, BoardDockRules.tapTurn(0, 1, false))
        assertEquals(0f, BoardDockRules.slide(true), 0f)
    }

    @Test
    fun unknownValuesFallBackToTheDefault() {
        val plain = BoardDockRules.Setup()
        assertEquals(plain, BoardDockRules.setup(mapOf(BoardDockRules.SHOW_KEY to "maybe",
            BoardDockRules.PAGES_KEY to 9, BoardDockRules.INFINITE_KEY to 3)))
        assertEquals(1, BoardDockRules.pages(null)); assertEquals(1, BoardDockRules.pages(0))
        assertEquals(1, BoardDockRules.pages(6)); assertEquals(1, BoardDockRules.pages(-2))
        assertEquals(1, BoardDockRules.pages("x")); assertEquals(1, BoardDockRules.pages(""))
        assertTrue(BoardDockRules.flag(null, true)); assertFalse(BoardDockRules.flag("", false))
        assertTrue(BoardDockRules.flag("yes", true))
    }

    @Test
    fun eachValueMapsToItsEffect() {
        val s = BoardDockRules.setup(mapOf(BoardDockRules.SHOW_KEY to false,
            BoardDockRules.PAGES_KEY to 3, BoardDockRules.INFINITE_KEY to true))
        assertFalse(s.shown); assertEquals(3, s.pages); assertTrue(s.infinite)
        assertFalse(BoardDockRules.isDefault(s))
        assertEquals(1f, BoardDockRules.slide(false), 0f)
        assertEquals(2, BoardDockRules.pages(2L)); assertEquals(4, BoardDockRules.pages(" 4 "))
        assertEquals(5, BoardDockRules.pages(BoardDockRules.MAX_PAGES))
        assertFalse(BoardDockRules.flag(" False ", true)); assertTrue(BoardDockRules.flag("TRUE", false))
        assertTrue(BoardDockRules.showsIndicator(2))
        assertEquals(5 until 7, BoardDockRules.slice(7, 5, 1))
        assertTrue(BoardDockRules.slice(7, 5, 2).isEmpty()); assertTrue(BoardDockRules.slice(3, 0, 0).isEmpty())
        assertEquals(1, BoardDockRules.turn(0, 1, 3, false)); assertEquals(2, BoardDockRules.turn(2, 1, 3, false))
        assertEquals(0, BoardDockRules.turn(0, -1, 3, false))
        assertEquals(0, BoardDockRules.turn(2, 1, 3, true)); assertEquals(2, BoardDockRules.turn(0, -1, 3, true))
        assertEquals(1, BoardDockRules.tapTurn(0, 3, false)); assertEquals(1, BoardDockRules.tapTurn(2, 3, false))
        assertEquals(0, BoardDockRules.tapTurn(2, 3, true))
        assertEquals(1, BoardDockRules.clampPage(4, 2)); assertEquals(0, BoardDockRules.clampPage(-1, 3))
        assertEquals(0, BoardDockRules.clampPage(2, 1))
        assertEquals("Dock page 1 of 2", BoardDockRules.pageLabel(0, 2))
        assertEquals("Dock page 3 of 3", BoardDockRules.pageLabel(2, 3))
    }
}

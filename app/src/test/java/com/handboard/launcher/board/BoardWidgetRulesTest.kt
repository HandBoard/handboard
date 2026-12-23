package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Snap resizing to the grid, Show resize handles and Open setup when adding (Widgets, Placement). */
class BoardWidgetRulesTest {
    private val tile = 100f
    private val pitch = 120f

    @Test
    fun defaultsKeepTodaysBehaviour() {
        val rules = BoardWidgetRules.rules(emptyMap<String, Any?>())
        assertEquals(BoardWidgetRules.Rules(), rules)
        assertTrue(BoardWidgetRules.isDefault(rules))
        assertTrue(rules.snap)
        assertTrue(rules.handles)
        assertTrue(rules.setup)
        assertTrue(BoardWidgetRules.showsHandles(rules, false))
        assertTrue(BoardWidgetRules.opensSetup(rules, true, true))
        assertTrue(BoardWidgetRules.opensSetup(rules, true, false))
    }

    @Test
    fun rowDefaultsSavedExplicitlyStillDefault() {
        val saved = mapOf<String, Any?>("set:wSnap" to true, "set:wHandles" to true, "set:wAsk" to true)
        assertTrue(BoardWidgetRules.isDefault(BoardWidgetRules.rules(saved)))
    }

    @Test
    fun oldSavedPrefsLoadUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work,w:7",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "homeWidgets" to "7:2x2",
            "set:overlap" to true, "set:wPinReq" to false, "set:wPinSc" to false, "set:gridRows" to 5
        )
        val rules = BoardWidgetRules.rules(old)
        assertTrue(BoardWidgetRules.isDefault(rules))
        assertEquals("homeWidgets", BoardFlow.KEY)
    }

    @Test
    fun keysAreTheExistingRowsAndExistOnce() {
        assertEquals("set:wSnap", BoardWidgetRules.SNAP_KEY)
        assertEquals("set:wHandles", BoardWidgetRules.HANDLES_KEY)
        assertEquals("set:wAsk", BoardWidgetRules.SETUP_KEY)
        val keys = listOf(BoardWidgetRules.SNAP_KEY, BoardWidgetRules.HANDLES_KEY, BoardWidgetRules.SETUP_KEY)
        keys.forEach { k -> assertEquals(1, keys.count { it == k }) }
        assertEquals("Resize handle", BoardWidgetRules.HANDLE_LABEL)
    }

    @Test
    fun eachValueMapsToItsRule() {
        val off = BoardWidgetRules.rules(mapOf<String, Any?>("set:wSnap" to false, "set:wHandles" to false, "set:wAsk" to false))
        assertFalse(off.snap)
        assertFalse(off.handles)
        assertFalse(off.setup)
        assertFalse(BoardWidgetRules.isDefault(off))
    }

    @Test
    fun togglesReadBooleansAndTextAndFallBack() {
        assertTrue(BoardWidgetRules.flag(true, false))
        assertTrue(BoardWidgetRules.flag(" TRUE ", false))
        assertFalse(BoardWidgetRules.flag("false", true))
        assertTrue(BoardWidgetRules.flag("maybe", true))
        assertFalse(BoardWidgetRules.flag(0, false))
        assertTrue(BoardWidgetRules.flag(null, true))
        val rules = BoardWidgetRules.rules(mapOf<String, Any?>("set:wSnap" to "false", "set:wHandles" to 3))
        assertFalse(rules.snap)
        assertTrue(rules.handles)
    }

    @Test
    fun handlesHideOnlyWithoutTalkBack() {
        val off = BoardWidgetRules.Rules(handles = false)
        assertFalse(BoardWidgetRules.showsHandles(off, false))
        assertTrue(BoardWidgetRules.showsHandles(off, true))
        assertTrue(BoardWidgetRules.showsHandles(BoardWidgetRules.Rules(), true))
    }

    @Test
    fun cellsRoundAndClamp() {
        assertEquals(1, BoardWidgetRules.cells(130f, pitch, tile, 4))
        assertEquals(2, BoardWidgetRules.cells(170f, pitch, tile, 4))
        assertEquals(4, BoardWidgetRules.cells(1000f, pitch, tile, 4))
        assertEquals(1, BoardWidgetRules.cells(-5f, pitch, tile, 4))
        assertEquals(1, BoardWidgetRules.cells(500f, 0f, tile, 4))
        assertEquals(1, BoardWidgetRules.cells(500f, pitch, tile, 0))
    }

    @Test
    fun snappedSpanStepsByWholeCells() {
        assertEquals(100f, BoardWidgetRules.span(130f, pitch, tile, 4, true), 0.001f)
        assertEquals(220f, BoardWidgetRules.span(170f, pitch, tile, 4, true), 0.001f)
        assertEquals(460f, BoardWidgetRules.span(1000f, pitch, tile, 4, true), 0.001f)
    }

    @Test
    fun freeSpanFollowsTheFingerWithinTheGrid() {
        assertEquals(130f, BoardWidgetRules.span(130f, pitch, tile, 4, false), 0.001f)
        assertEquals(287.5f, BoardWidgetRules.span(287.5f, pitch, tile, 4, false), 0.001f)
        assertEquals(100f, BoardWidgetRules.span(50f, pitch, tile, 4, false), 0.001f)
        assertEquals(460f, BoardWidgetRules.span(1000f, pitch, tile, 4, false), 0.001f)
        assertEquals(tile, BoardWidgetRules.span(300f, 0f, tile, 4, false), 0.001f)
    }

    @Test
    fun releasedFreeSpanSettlesOnTheSnappedSize() {
        val free = BoardWidgetRules.span(287.5f, pitch, tile, 4, false)
        val settled = BoardWidgetRules.span(free, pitch, tile, 4, true)
        assertEquals(340f, settled, 0.001f)
        assertEquals(3, BoardWidgetRules.cells(free, pitch, tile, 4))
    }

    @Test
    fun setupIsSkippedOnlyWhenOffAndOptional() {
        val off = BoardWidgetRules.Rules(setup = false)
        assertFalse(BoardWidgetRules.opensSetup(off, true, true))
        assertTrue(BoardWidgetRules.opensSetup(off, true, false))
        assertFalse(BoardWidgetRules.opensSetup(off, false, true))
        assertFalse(BoardWidgetRules.opensSetup(BoardWidgetRules.Rules(), false, false))
    }
}

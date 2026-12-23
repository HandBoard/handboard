package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Widget look settings: Padding, Round corners, Corner radius, Frame. */
class BoardWidgetLookTest {
    private val density = 2.0f

    @Test
    fun defaultsDrawTodaysWidgets() {
        val look = BoardWidgetLook.look(emptyMap<String, Any?>())
        assertEquals(BoardWidgetLook.Look(), look)
        assertTrue(BoardWidgetLook.isDefault(look))
        assertTrue(BoardWidgetLook.drawsToday(look))
        assertEquals(BoardWidgetLook.Pad.NONE, look.padding)
        assertFalse(look.round)
        assertEquals(8, look.radiusDp)
        assertFalse(look.frame)
    }

    @Test
    fun rowDefaultsSavedExplicitlyStillDrawToday() {
        val saved = mapOf<String, Any?>(
            "set:wPad" to "None", "set:wRound" to false,
            "set:wRadius" to 8, "set:wFrame" to false
        )
        val look = BoardWidgetLook.look(saved)
        assertTrue(BoardWidgetLook.isDefault(look))
        assertTrue(BoardWidgetLook.drawsToday(look))
    }

    @Test
    fun oldSavedPrefsLoadUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "set:iconPack" to "Theme tiles",
            "set:icShape" to "theme", "set:icCache" to true, "set:gridRows" to 5
        )
        val look = BoardWidgetLook.look(old)
        assertTrue(BoardWidgetLook.isDefault(look))
        assertTrue(BoardWidgetLook.drawsToday(look))
        assertNotEquals(BoardIconPackChoice.KEY, BoardWidgetLook.PAD_KEY)
    }

    @Test
    fun keysAreTheExistingRows() {
        assertEquals("set:wPad", BoardWidgetLook.PAD_KEY)
        assertEquals("set:wRound", BoardWidgetLook.ROUND_KEY)
        assertEquals("set:wRadius", BoardWidgetLook.RADIUS_KEY)
        assertEquals("set:wFrame", BoardWidgetLook.FRAME_KEY)
    }

    @Test
    fun padChoicesExistOnce() {
        val labels = BoardWidgetLook.pads().map { it.first }
        assertEquals(listOf("None", "Small", "Medium", "Large", "Extra large"), labels)
        labels.forEach { l -> assertEquals(1, labels.count { it == l }) }
        BoardWidgetLook.pads().forEach { assertEquals(it.first, it.second) }
    }

    @Test
    fun padValuesMapAndUnknownFallsBack() {
        assertEquals(BoardWidgetLook.Pad.SMALL, BoardWidgetLook.pad("Small"))
        assertEquals(BoardWidgetLook.Pad.MEDIUM, BoardWidgetLook.pad(" medium "))
        assertEquals(BoardWidgetLook.Pad.NONE, BoardWidgetLook.pad("None"))
        assertEquals(BoardWidgetLook.Pad.NONE, BoardWidgetLook.pad("Large padding"))
        assertEquals(BoardWidgetLook.Pad.NONE, BoardWidgetLook.pad(3))
        assertEquals(BoardWidgetLook.Pad.NONE, BoardWidgetLook.pad(null))
    }

    @Test
    fun paddingPxCalculatesCorrectly() {
        assertEquals(0f, BoardWidgetLook.paddingPx(BoardWidgetLook.Pad.NONE, density), 0.001f)
        assertEquals(8f, BoardWidgetLook.paddingPx(BoardWidgetLook.Pad.SMALL, density), 0.001f)
        assertEquals(16f, BoardWidgetLook.paddingPx(BoardWidgetLook.Pad.MEDIUM, density), 0.001f)
        assertEquals(24f, BoardWidgetLook.paddingPx(BoardWidgetLook.Pad.LARGE, density), 0.001f)
        assertEquals(32f, BoardWidgetLook.paddingPx(BoardWidgetLook.Pad.EXTRA, density), 0.001f)
    }

    @Test
    fun radiusPxCalculatesCorrectly() {
        assertEquals(16f, BoardWidgetLook.radiusPx(8, density), 0.001f)
        assertEquals(0f, BoardWidgetLook.radiusPx(0, density), 0.001f)
        assertEquals(56f, BoardWidgetLook.radiusPx(28, density), 0.001f)
    }

    @Test
    fun togglesReadBooleansAndText() {
        assertTrue(BoardWidgetLook.flag(true, false))
        assertTrue(BoardWidgetLook.flag("true", false))
        assertFalse(BoardWidgetLook.flag("FALSE", true))
        assertTrue(BoardWidgetLook.flag("yes", true))
        assertFalse(BoardWidgetLook.flag(1, false))
        assertTrue(BoardWidgetLook.flag(null, true))
        val look = BoardWidgetLook.look(mapOf<String, Any?>("set:wRound" to "true", "set:wFrame" to false))
        assertTrue(look.round)
        assertFalse(look.frame)
    }

    @Test
    fun lookMapsAllKeys() {
        val saved = mapOf<String, Any?>(
            "set:wPad" to "Large", "set:wRound" to true,
            "set:wRadius" to 16, "set:wFrame" to true
        )
        val look = BoardWidgetLook.look(saved)
        assertEquals(BoardWidgetLook.Pad.LARGE, look.padding)
        assertTrue(look.round)
        assertEquals(16, look.radiusDp)
        assertTrue(look.frame)
        assertFalse(BoardWidgetLook.isDefault(look))
        assertFalse(BoardWidgetLook.drawsToday(look))
    }
}

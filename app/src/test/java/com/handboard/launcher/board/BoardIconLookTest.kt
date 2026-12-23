package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Icon pack, Themed icons, Normalise legacy icons and Legacy icon background (Look and feel, Icon style). */
class BoardIconLookTest {
    private val ink = 0xFF101010.toInt()
    private val paper = 0xFFF0E8D0.toInt()

    @Test
    fun defaultsDrawTodaysTiles() {
        val look = BoardIconLook.look(emptyMap<String, Any?>())
        assertEquals(BoardIconLook.Look(), look)
        assertTrue(BoardIconLook.isDefault(look))
        assertTrue(BoardIconLook.drawsToday(look))
        assertEquals(BoardIconLook.Source.BOARD_PIXEL, look.source)
        assertFalse(look.themed)
        assertTrue(look.normalise)
        assertEquals(0xFFFFFFFF.toInt(), look.background)
        assertFalse(BoardIconLook.drawsReal(look, true))
        assertFalse(BoardIconLook.drawsReal(look, false))
        assertFalse(BoardIconLook.framesLegacy(look, false))
    }

    @Test
    fun rowDefaultsSavedExplicitlyStillDrawToday() {
        val saved = mapOf<String, Any?>(
            "set:icPack" to "Board pixel", "set:icTheme" to false,
            "set:icNorm" to true, "set:icBg" to "#FFFFFF"
        )
        val look = BoardIconLook.look(saved)
        assertTrue(BoardIconLook.isDefault(look))
        assertTrue(BoardIconLook.drawsToday(look))
    }

    @Test
    fun oldSavedPrefsLoadUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "set:iconPack" to "Theme tiles",
            "set:icShape" to "theme", "set:icCache" to true, "set:gridRows" to 5
        )
        val look = BoardIconLook.look(old)
        assertTrue(BoardIconLook.isDefault(look))
        assertTrue(BoardIconLook.drawsToday(look))
        assertNotEquals(BoardIconPackChoice.KEY, BoardIconLook.PACK_KEY)
    }

    @Test
    fun keysAreTheExistingRows() {
        assertEquals("set:icPack", BoardIconLook.PACK_KEY)
        assertEquals("set:icTheme", BoardIconLook.THEMED_KEY)
        assertEquals("set:icNorm", BoardIconLook.NORM_KEY)
        assertEquals("set:icBg", BoardIconLook.BG_KEY)
    }

    @Test
    fun iconPackChoicesExistOnce() {
        val labels = BoardIconLook.sources().map { it.first }
        assertEquals(listOf("Board pixel", "App icons", "Adaptive icons only"), labels)
        labels.forEach { l -> assertEquals(1, labels.count { it == l }) }
        BoardIconLook.sources().forEach { assertEquals(it.first, it.second) }
    }

    @Test
    fun sourceValuesMapAndUnknownFallsBack() {
        assertEquals(BoardIconLook.Source.APP_ICONS, BoardIconLook.source("App icons"))
        assertEquals(BoardIconLook.Source.ADAPTIVE_ONLY, BoardIconLook.source(" adaptive icons ONLY "))
        assertEquals(BoardIconLook.Source.BOARD_PIXEL, BoardIconLook.source("Board pixel"))
        assertEquals(BoardIconLook.Source.BOARD_PIXEL, BoardIconLook.source("Theme tiles"))
        assertEquals(BoardIconLook.Source.BOARD_PIXEL, BoardIconLook.source(3))
        assertEquals(BoardIconLook.Source.BOARD_PIXEL, BoardIconLook.source(null))
    }

    @Test
    fun ownIconsFollowTheIconPackChoice() {
        val app = BoardIconLook.Look(source = BoardIconLook.Source.APP_ICONS)
        val adaptiveOnly = BoardIconLook.Look(source = BoardIconLook.Source.ADAPTIVE_ONLY)
        assertTrue(BoardIconLook.drawsReal(app, true))
        assertTrue(BoardIconLook.drawsReal(app, false))
        assertTrue(BoardIconLook.drawsReal(adaptiveOnly, true))
        assertFalse(BoardIconLook.drawsReal(adaptiveOnly, false))
        assertFalse(BoardIconLook.drawsToday(app))
        assertFalse(BoardIconLook.drawsToday(adaptiveOnly))
    }

    @Test
    fun normaliseFramesOnlyOwnLegacyIcons() {
        val app = BoardIconLook.Look(source = BoardIconLook.Source.APP_ICONS)
        assertTrue(BoardIconLook.framesLegacy(app, false))
        assertFalse(BoardIconLook.framesLegacy(app, true))
        assertFalse(BoardIconLook.framesLegacy(app.copy(normalise = false), false))
        val adaptiveOnly = BoardIconLook.Look(source = BoardIconLook.Source.ADAPTIVE_ONLY)
        assertFalse(BoardIconLook.framesLegacy(adaptiveOnly, false))
        assertEquals(20f, BoardIconLook.inset(160f), 0.001f)
    }

    @Test
    fun pixelTilesIgnoreLegacyRowsButNotThemedIcons() {
        val red = 0xFFFF0000.toInt()
        assertTrue(BoardIconLook.drawsToday(BoardIconLook.Look(normalise = false, background = red)))
        assertFalse(BoardIconLook.drawsToday(BoardIconLook.Look(themed = true)))
    }

    @Test
    fun togglesReadBooleansAndText() {
        assertTrue(BoardIconLook.flag(true, false))
        assertTrue(BoardIconLook.flag("true", false))
        assertFalse(BoardIconLook.flag("FALSE", true))
        assertTrue(BoardIconLook.flag("yes", true))
        assertFalse(BoardIconLook.flag(1, false))
        assertTrue(BoardIconLook.flag(null, true))
        val look = BoardIconLook.look(mapOf<String, Any?>("set:icTheme" to "true", "set:icNorm" to false))
        assertTrue(look.themed)
        assertFalse(look.normalise)
    }

    @Test
    fun legacyBackgroundParsesColoursAndFallsBack() {
        val white = 0xFFFFFFFF.toInt()
        assertEquals(0xFFFF0000.toInt(), BoardIconLook.background("#FF0000"))
        assertEquals(0xFFFF0000.toInt(), BoardIconLook.background("ff0000"))
        assertEquals(0x80112233.toInt(), BoardIconLook.background("#80112233"))
        assertEquals(0xFF000000.toInt(), BoardIconLook.background("#000000"))
        assertEquals(0xFF00FF00.toInt(), BoardIconLook.background(0xFF00FF00.toInt()))
        assertEquals(white, BoardIconLook.background("#12345"))
        assertEquals(white, BoardIconLook.background("#GG0000"))
        assertEquals(white, BoardIconLook.background("red"))
        assertEquals(white, BoardIconLook.background(null))
        assertEquals(0xFF0000FF.toInt(), BoardIconLook.look(mapOf<String, Any?>("set:icBg" to "#0000FF")).background)
    }

    @Test
    fun themedIconsMapDarkToInkAndLightToPaper() {
        val m = BoardIconLook.duotone(ink, paper)
        assertEquals(20, m.size)
        assertEquals(1f, m[18], 0f)
        assertEquals(0f, m[15], 0f)
        assertEquals(0f, m[16], 0f)
        assertEquals(0f, m[17], 0f)
        assertEquals(0f, m[19], 0f)
        assertEquals(ink, BoardIconLook.tone(0xFF000000.toInt(), ink, paper))
        assertEquals(paper, BoardIconLook.tone(0xFFFFFFFF.toInt(), ink, paper))
        assertEquals((0x80 shl 24) or (ink and 0xFFFFFF), BoardIconLook.tone(0x80000000.toInt(), ink, paper))
        assertEquals(paper, BoardIconLook.tone(0xFF000000.toInt(), paper, ink))
    }

    @Test
    fun bitmapSizeHasAFloorAndSteps() {
        assertEquals(96, BoardIconLook.bitmapPx(0f))
        assertEquals(96, BoardIconLook.bitmapPx(96f))
        assertEquals(160, BoardIconLook.bitmapPx(150f))
        assertEquals(160, BoardIconLook.bitmapPx(160f))
        assertEquals(192, BoardIconLook.bitmapPx(161f))
    }
}

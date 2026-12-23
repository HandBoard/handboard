package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wallpaper source: built-in or system wallpaper, dim in both modes, readable labels. */
class BoardWallpaperSourceTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val grey = 0xFF808080.toInt()
    private val ratio: (Int, Int) -> Double = ::contrastRatio
    private val pairs = listOf(white to black, 0xFFDAD2B4.toInt() to 0xFF202020.toInt())
    private val inks = listOf(black, white, grey, 0xFF0000D4.toInt(), 0xFFDD0806.toInt())

    @Test
    fun defaultIsBuiltIn() {
        val mode = BoardWallpaperSource.fromPrefs(emptyMap<String, Any?>())
        assertEquals(BoardWallpaperSource.Mode.BUILT_IN, mode)
        assertFalse(BoardWallpaperSource.showsSystem(mode))
        assertFalse(BoardWallpaperSource.needsPlate(mode))
    }

    @Test
    fun modeSavesAndLoads() {
        val saved = mapOf<String, Any?>("set:wpSource" to "System wallpaper")
        assertEquals(BoardWallpaperSource.Mode.SYSTEM, BoardWallpaperSource.fromPrefs(saved))
        assertTrue(BoardWallpaperSource.showsSystem(BoardWallpaperSource.Mode.SYSTEM))
        assertTrue(BoardWallpaperSource.needsPlate(BoardWallpaperSource.Mode.SYSTEM))
        assertEquals(BoardWallpaperSource.Mode.SYSTEM, BoardWallpaperSource.mode(" system WALLPAPER "))
        assertEquals(BoardWallpaperSource.Mode.BUILT_IN, BoardWallpaperSource.mode("Built-in"))
        BoardWallpaperSource.Mode.values().forEach {
            assertEquals(it, BoardWallpaperSource.mode(it.label))
        }
    }

    @Test
    fun unknownFallsBackToBuiltIn() {
        listOf<Any?>(null, "", "Photo", 3, true, listOf("System wallpaper")).forEach {
            assertEquals(BoardWallpaperSource.Mode.BUILT_IN, BoardWallpaperSource.mode(it))
        }
    }

    @Test
    fun oldSavedPrefsLoadUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "set:wpDim" to true,
            "set:wpDimAmt" to 40, "set:wpScroll" to true, "set:gridRows" to 5
        )
        val copy = HashMap(old)
        assertEquals(BoardWallpaperSource.Mode.BUILT_IN, BoardWallpaperSource.fromPrefs(old))
        assertEquals(copy, old)
    }

    @Test
    fun keyAndChoicesExistOnce() {
        assertEquals("set:wpSource", BoardWallpaperSource.KEY)
        assertEquals("Wallpaper source", BoardWallpaperSource.ROW_LABEL)
        listOf("set:wpDim", "set:wpDimAmt", "set:wpScroll", "set:wpFit", "set:nmWall").forEach {
            assertNotEquals(it, BoardWallpaperSource.KEY)
        }
        val labels = BoardWallpaperSource.modes().map { it.first }
        assertEquals(listOf("Built-in", "System wallpaper"), labels)
        labels.forEach { l -> assertEquals(1, labels.count { it == l }) }
        BoardWallpaperSource.modes().forEach { assertEquals(it.first, it.second) }
    }

    @Test
    fun pickerSwitchesOnlyWhenWallpaperChanged() {
        val b = BoardWallpaperSource.Mode.BUILT_IN
        val s = BoardWallpaperSource.Mode.SYSTEM
        assertEquals(b, BoardWallpaperSource.afterPicker(b, 5, 5))
        assertEquals(s, BoardWallpaperSource.afterPicker(b, 5, 6))
        assertEquals(s, BoardWallpaperSource.afterPicker(s, 5, 5))
        assertEquals(s, BoardWallpaperSource.afterPicker(b, -1, 7))
        assertEquals(s, BoardWallpaperSource.afterPicker(b, 5, -1))
    }

    @Test
    fun dimAppliesToBothModes() {
        listOf(0, 20, 60, 100).forEach { p ->
            listOf(true, false).forEach { on ->
                val want = BoardDim.alpha(on, p)
                assertEquals(want, BoardWallpaperSource.dimAlpha(BoardWallpaperSource.Mode.BUILT_IN, on, p))
                assertEquals(want, BoardWallpaperSource.dimAlpha(BoardWallpaperSource.Mode.SYSTEM, on, p))
            }
        }
        assertNotEquals(
            BoardWallpaperSource.dimAlpha(BoardWallpaperSource.Mode.SYSTEM, false, 60),
            BoardWallpaperSource.dimAlpha(BoardWallpaperSource.Mode.SYSTEM, true, 60)
        )
    }

    @Test
    fun overComposites() {
        assertEquals(white, BoardWallpaperSource.over(0x00000000, white))
        assertEquals(grey, BoardWallpaperSource.over(grey, white))
        val half = BoardWallpaperSource.over(0x80000000.toInt(), white)
        assertEquals(0xFF, (half ushr 24) and 0xFF)
        assertTrue(((half shr 16) and 0xFF) in 127..128)
        assertEquals(0xE0, (BoardWallpaperSource.plateFill(white) ushr 24) and 0xFF)
    }

    @Test
    fun labelMeetsAAOnLightAndDark() {
        pairs.forEach { (light, dark) ->
            val walls = listOf(white, black, grey, light, dark)
            inks.forEach { ink ->
                val plate = BoardWallpaperSource.plate(ink, light, dark, ratio)
                assertTrue(plate == light || plate == dark)
                val text = BoardWallpaperSource.ink(ink, plate, light, dark, ratio)
                walls.forEach { wall ->
                    val fill = BoardWallpaperSource.over(BoardWallpaperSource.plateFill(plate), wall)
                    assertTrue(ratio(text, fill) >= BoardWallpaperSource.MIN_CONTRAST)
                }
            }
        }
    }

    @Test
    fun readableInkIsKept() {
        val plate = BoardWallpaperSource.plate(black, white, black, ratio)
        assertEquals(white, plate)
        assertEquals(black, BoardWallpaperSource.ink(black, plate, white, black, ratio))
    }
}

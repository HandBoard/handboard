package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test of the style kit wallpaper and icon treatment.
 * Pure JVM: checks only the behaviour of BoardKitSource and the data of the registered kits.
 */
class BoardKitSourceTest {

    private val greybox = BoardStyleKits.GREYBOX
    private val ink = 0xFF000000.toInt()
    private val paper = 0xFFFFFFFF.toInt()

    @Test
    fun pickOrderIsOwnPackKitTheme() {
        assertEquals(KitSource.OWN, BoardKitSource.pick(true, "pack.x", true))
        assertEquals(KitSource.PACK, BoardKitSource.pick(false, "pack.x", true))
        assertEquals(KitSource.KIT, BoardKitSource.pick(false, "", true))
        assertEquals(KitSource.THEME, BoardKitSource.pick(false, "", false))
    }

    @Test
    fun oneBitGivesTwoColoursOnly() {
        val w = 16
        val h = 16
        val luma = IntArray(w * h) { i -> (i * 255) / (w * h - 1) }
        val out = BoardKitSource.oneBit(luma, w, h, ink, paper)
        assertEquals(w * h, out.size)
        assertEquals(setOf(ink, paper), out.toSet())
    }

    @Test
    fun oneBitSolidExtremes() {
        val dark = IntArray(4) { 0 }
        val light = IntArray(4) { 255 }
        assertEquals(setOf(ink), BoardKitSource.oneBit(dark, 2, 2, ink, paper).toSet())
        assertEquals(setOf(paper), BoardKitSource.oneBit(light, 2, 2, ink, paper).toSet())
    }

    @Test
    fun checkerGivesPaperAndShadeOnly() {
        val shade = 0xFF808080.toInt()
        val colours = HashSet<Int>()
        for (y in 0 until 64) {
            for (x in 0 until 64) colours.add(BoardKitSource.checkerAt(x, y, 16, paper, shade))
        }
        assertEquals(setOf(paper, shade), colours)
        assertEquals(paper, BoardKitSource.checkerAt(0, 0, 16, paper, shade))
        assertEquals(shade, BoardKitSource.checkerAt(16, 0, 16, paper, shade))
    }

    @Test
    fun lumaOfBlackAndWhite() {
        assertEquals(0, BoardKitSource.luma(ink))
        assertEquals(255, BoardKitSource.luma(paper))
    }

    @Test
    fun greyboxIsTreatedByDayAndNight() {
        assertTrue(BoardKitSource.wallpaperTreated(greybox, false))
        assertTrue(BoardKitSource.wallpaperTreated(greybox, true))
        assertTrue(BoardKitSource.iconTreated(greybox, false))
        assertTrue(BoardKitSource.iconTreated(greybox, true))
    }

    @Test
    fun greyboxIsFoundByThemeName() {
        assertEquals(BoardStyleKits.GREYBOX_ID, BoardStyleKits.forTheme("Greybox").id)
        for (def in BoardThemes.builtIn) assertEquals(def.id, BoardStyleKits.forTheme(def.name), BoardStyleKits.forTheme(def.id))
    }

    @Test
    fun defaultKitTreatsNothing() {
        val kit = BoardStyleKits.DEFAULT
        assertFalse(BoardKitSource.wallpaperTreated(kit, false))
        assertFalse(BoardKitSource.wallpaperTreated(kit, true))
        assertFalse(BoardKitSource.iconTreated(kit, false))
        assertFalse(BoardKitSource.iconTreated(kit, true))
    }

    @Test
    fun unknownThemeKeepsTodaysIconsAndWallpaper() {
        val kit = BoardStyleKits.forTheme("No such theme")
        assertEquals(BoardStyleKits.DEFAULT, kit)
        val wallTreated = BoardKitSource.wallpaperTreated(kit, false)
        val iconTreated = BoardKitSource.iconTreated(kit, false)
        assertEquals(KitSource.THEME, BoardKitSource.pick(false, "", wallTreated))
        assertEquals(KitSource.THEME, BoardKitSource.pick(false, "", iconTreated))
    }

    @Test
    fun everyRegisteredKitUsesOnlyItsOwnPalette() {
        for (kit in BoardStyleKits.all) {
            for (night in listOf(false, true)) {
                val palette = kit.palette(night) ?: continue
                if (!BoardKitSource.iconTreated(kit, night)) continue
                val luma = IntArray(9) { it * 32 }
                val out = BoardKitSource.oneBit(luma, 3, 3, palette.ink, palette.paper)
                assertTrue(
                    "kit ${kit.id} must draw with its own two colours",
                    setOf(palette.ink, palette.paper).containsAll(out.toSet())
                )
            }
        }
    }
}

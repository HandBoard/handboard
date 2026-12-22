package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** Acceptance test of bolt D20: the Greybox style kit is pure data, registered once, readable and two-colour. */
class BoardGreyboxKitTest {

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    private fun luminance(argb: Int): Double {
        fun lin(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(16) + 0.7152 * lin(8) + 0.0722 * lin(0)
    }

    private fun ratio(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun palettes(): List<KitPalette> =
        listOf(BoardStyleKits.GREYBOX.day!!, BoardStyleKits.GREYBOX.night!!)

    @Test
    fun greyboxIsRegisteredExactlyOnce() {
        assertEquals(1, BoardStyleKits.all.count { it.id == BoardStyleKits.GREYBOX_ID })
        assertEquals(1, BoardStyleKits.all.count { it.name == "Greybox" })
        assertSame(BoardStyleKits.GREYBOX, BoardStyleKits.forTheme("Greybox"))
    }

    @Test
    fun everyRegisteredKitHasAUniqueIdAndIsFoundByItsName() {
        val ids = BoardStyleKits.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (kit in BoardStyleKits.all) {
            assertSame(kit, BoardStyleKits.forTheme(kit.name))
        }
    }

    @Test
    fun greyboxHasADayAndANightPalette() {
        val kit = BoardStyleKits.GREYBOX
        assertNotNull(kit.day)
        assertNotNull(kit.night)
        assertNotEquals(kit.day, kit.night)
        assertSame(kit.day, kit.palette(false))
        assertSame(kit.night, kit.palette(true))
    }

    @Test
    fun everyTextAndBackgroundPairReachesAA() {
        for (p in palettes()) {
            assertTrue(ratio(p.ink, p.paper) >= 4.5)
            assertTrue(ratio(p.muted, p.paper) >= 4.5)
            assertTrue(ratio(p.panelInk, p.panel) >= 4.5)
            assertTrue(ratio(p.paper, p.ink) >= 4.5)
        }
    }

    @Test
    fun theTwoColoursAreBlackAndWhiteAndGreyIsOnlyForPatterns() {
        val day = BoardStyleKits.GREYBOX.day!!
        val night = BoardStyleKits.GREYBOX.night!!
        assertEquals(white, day.paper)
        assertEquals(black, day.ink)
        assertEquals(black, night.paper)
        assertEquals(white, night.ink)
        for (p in palettes()) {
            assertNotEquals(p.paper, p.shade)
            assertNotEquals(p.ink, p.shade)
            assertEquals(0xFF, (p.shade ushr 24) and 0xFF)
            assertEquals(0xFF, (p.paper ushr 24) and 0xFF)
            assertEquals(0xFF, (p.ink ushr 24) and 0xFF)
        }
    }

    @Test
    fun greyboxChoosesItsOwnTreatments() {
        val kit = BoardStyleKits.GREYBOX
        assertEquals(KitFrame.FRAMED, kit.frame)
        assertEquals(KitTitleBar.STRIPED, kit.titleBar)
        assertEquals(KitButton.SQUARE, kit.button)
        assertEquals(KitBevel.NONE, kit.bevel)
        assertEquals(KitWallpaper.CHECKER, kit.wallpaper)
        assertEquals(KitIcon.DITHER_1BIT, kit.icon)
    }

    @Test
    fun aThemeWithoutAKitGetsTheUnchangedDefaultKit() {
        val kit = BoardStyleKits.forTheme("a theme that has no kit")
        assertSame(BoardStyleKits.DEFAULT, kit)
        assertNull(kit.day)
        assertNull(kit.night)
        assertNull(kit.palette(true))
        assertEquals(KitFrame.CURRENT, kit.frame)
        assertEquals(KitTitleBar.CURRENT, kit.titleBar)
        assertEquals(KitButton.CURRENT, kit.button)
        assertEquals(KitBevel.CURRENT, kit.bevel)
        assertEquals(KitWallpaper.CURRENT, kit.wallpaper)
        assertEquals(KitIcon.CURRENT, kit.icon)
        assertFalse(BoardStyleKits.all.contains(BoardStyleKits.DEFAULT))
    }

    @Test
    fun anyOldSavedThemeValueStillResolvesWithoutError() {
        assertSame(BoardStyleKits.DEFAULT, BoardStyleKits.forTheme(""))
        assertSame(BoardStyleKits.DEFAULT, BoardStyleKits.forTheme("greybox "))
        assertSame(BoardStyleKits.DEFAULT, BoardStyleKits.forTheme("some older saved value"))
    }

    @Test
    fun theKitNamesAreNeutralWords() {
        for (kit in BoardStyleKits.all + BoardStyleKits.DEFAULT) {
            assertTrue(kit.id.isNotEmpty() && kit.id == kit.id.lowercase())
            assertTrue(kit.name.isNotEmpty())
            assertFalse(kit.id.any { it.isDigit() })
        }
    }
}

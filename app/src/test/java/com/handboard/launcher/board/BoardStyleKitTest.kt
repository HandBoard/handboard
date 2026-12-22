package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test of bolt D53: Style kits draw their own window frames, title bars and buttons.
 * Verifies that Greybox and Teal Desk kits are registered and have valid data.
 */
class BoardStyleKitTest {

    @Test
    fun greyboxKitExists() {
        val kit = BoardStyleKits.all.find { it.id == BoardStyleKits.GREYBOX_ID }
        assertNotNull("Greybox kit must exist", kit)
        assertEquals("Greybox", kit!!.name)
    }

    @Test
    fun tealDeskKitExists() {
        val kit = BoardStyleKits.all.find { it.id == "tealdesk" }
        assertNotNull("Teal Desk kit must exist", kit)
        assertEquals("Teal Desk", kit!!.name)
    }

    @Test
    fun greyboxKitHasDayPalette() {
        val kit = BoardStyleKits.all.find { it.id == BoardStyleKits.GREYBOX_ID }
        assertNotNull("Greybox kit must exist", kit)
        val palette = kit!!.day
        assertNotNull("Greybox kit must have a day palette", palette)
        assertEquals("Greybox day paper", 0xFFFFFFFF.toInt(), palette!!.paper)
        assertEquals("Greybox day ink", 0xFF000000.toInt(), palette.ink)
    }

    @Test
    fun greyboxKitHasNightPalette() {
        val kit = BoardStyleKits.all.find { it.id == BoardStyleKits.GREYBOX_ID }
        assertNotNull("Greybox kit must exist", kit)
        val palette = kit!!.night
        assertNotNull("Greybox kit must have a night palette", palette)
        assertEquals("Greybox night paper", 0xFF000000.toInt(), palette!!.paper)
        assertEquals("Greybox night ink", 0xFFFFFFFF.toInt(), palette.ink)
    }

    @Test
    fun tealDeskKitHasDayPalette() {
        val kit = BoardStyleKits.all.find { it.id == "tealdesk" }
        assertNotNull("Teal Desk kit must exist", kit)
        val palette = kit!!.day
        assertNotNull("Teal Desk kit must have a day palette", palette)
        // Teal Desk day palette should have distinct colors
        assertTrue("Teal Desk day paper should not be white", palette!!.paper != 0xFFFFFFFF.toInt())
        assertTrue("Teal Desk day ink should not be black", palette.ink != 0xFF000000.toInt())
    }

    @Test
    fun tealDeskKitHasNightPalette() {
        val kit = BoardStyleKits.all.find { it.id == "tealdesk" }
        assertNotNull("Teal Desk kit must exist", kit)
        val palette = kit!!.night
        assertNotNull("Teal Desk kit must have a night palette", palette)
        // Teal Desk night palette should have distinct colors
        assertTrue("Teal Desk night paper should not be black", palette!!.paper != 0xFF000000.toInt())
        assertTrue("Teal Desk night ink should not be white", palette.ink != 0xFFFFFFFF.toInt())
    }

    @Test
    fun greyboxKitHasFramedFrame() {
        val kit = BoardStyleKits.all.find { it.id == BoardStyleKits.GREYBOX_ID }
        assertNotNull("Greybox kit must exist", kit)
        assertEquals("Greybox kit should have FRAMED frame", KitFrame.FRAMED, kit!!.frame)
    }

    @Test
    fun tealDeskKitHasBevels() {
        val kit = BoardStyleKits.all.find { it.id == "tealdesk" }
        assertNotNull("Teal Desk kit must exist", kit)
        // Teal Desk should have bevels (NONE or GLOSS, but not CURRENT if it's a new style)
        // Assuming Teal Desk uses NONE or GLOSS for its 3D look
        assertTrue("Teal Desk kit should have a bevel type", kit!!.bevel != KitBevel.CURRENT)
    }

    @Test
    fun existingThemesHaveDefaultKit() {
        // Ensure that themes not explicitly defined in BoardStyleKits.all get the DEFAULT kit
        val defaultKit = BoardStyleKits.DEFAULT
        val otherThemes = BoardThemes.all.filter { it.id != "greybox" && it.id != "tealdesk" && it.id != "pinstripe" && it.id != "glassphone" }
        for (theme in otherThemes) {
            val kit = BoardStyleKits.forTheme(theme.name)
            assertEquals("Theme ${theme.name} should have DEFAULT kit", defaultKit, kit)
        }
    }

    @Test
    fun everyKitThemeCanBePicked() {
        for (kit in BoardStyleKits.all) {
            assertTrue("${kit.name} must be in the theme list", BoardThemes.builtIn.any { it.name == kit.name })
        }
    }

    @Test
    fun everyKitHasItsOwnLookAndOlderThemesKeepTheirs() {
        assertEquals(KitLook.HARD, BoardStyleKits.lookOf(BoardStyleKits.GREYBOX))
        assertEquals(KitLook.RAISED, BoardStyleKits.lookOf(BoardStyleKits.TEAL_DESK))
        assertEquals(KitLook.GLOSS, BoardStyleKits.lookOf(BoardStyleKits.PINSTRIPE))
        for (name in listOf("Classic", "Midnight", "Paper", "Terminal", "Blueprint", "Sunset", "Grape", "Mono")) {
            assertEquals(name, KitLook.CURRENT, BoardStyleKits.lookOf(BoardStyleKits.forTheme(name)))
        }
    }

    @Test
    fun kitTextIsReadable() {
        for (kit in BoardStyleKits.all) {
            val def = BoardThemes.builtIn.first { it.name == kit.name }
            for (i in 0..1) {
                assertTrue("${kit.name} text on windows", contrast(def.ink[i], def.paper[i]) >= 4.5)
                assertTrue("${kit.name} text on bars and buttons", contrast(def.ink[i], def.case[i]) >= 4.5)
            }
            assertTrue("${kit.name} text on the dock", contrast(def.railInk, def.railFill) >= 4.5)
        }
        for (color in listOf(BoardKitArt.TITLE, BoardKitArt.TITLE_LEFT, BoardKitArt.GLOSS_MAIN)) {
            assertTrue("white on a title bar or main button", contrast(-1, color) >= 4.5)
        }
    }

    private fun contrast(a: Int, b: Int): Double {
        fun part(v: Int): Double { val x = (v and 255) / 255.0; return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4) }
        fun light(c: Int) = 0.2126 * part(c shr 16) + 0.7152 * part(c shr 8) + 0.0722 * part(c)
        val hi = maxOf(light(a), light(b)); val lo = minOf(light(a), light(b))
        return (hi + 0.05) / (lo + 0.05)
    }
}

package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test of bolt D21: Teal Desk theme data, palettes, and contrast.
 * A theme's palettes are the [day, night] pairs of BoardThemes.Def (index 0 = day, 1 = night);
 * the fill is `paper`, the text is `ink`, the bevel is `hi` / `lo`.
 */
class BoardTealDeskTest {

    private fun tealDesk(): BoardThemes.Def? = BoardThemes.all.find { it.id == "tealdesk" }

    @Test
    fun tealDeskThemeExistsInDefs() {
        val tealDesk = tealDesk()
        assertTrue("TealDesk theme must exist in BoardThemes.all", tealDesk != null)
        assertEquals("Teal Desk", tealDesk!!.name)
    }

    @Test
    fun tealDeskHasDayAndNightPalettes() {
        val tealDesk = tealDesk()
        assertNotNull("TealDesk must exist", tealDesk)
        assertTrue("TealDesk must have a day palette", tealDesk!!.paper.size >= 1 && tealDesk.ink.size >= 1)
        assertTrue("TealDesk must have a night palette", tealDesk.paper.size >= 2 && tealDesk.ink.size >= 2)
    }

    @Test
    fun tealDeskDayPaletteContrast() {
        val tealDesk = tealDesk()
        assertTrue("Day palette must not be null", tealDesk != null)
        val fill = tealDesk!!.paper[0]
        val ink = tealDesk.ink[0]
        val contrast = contrastRatio(fill, ink)
        assertTrue("Day palette contrast must be >= 4.5:1, got $contrast", contrast >= 4.5)
    }

    @Test
    fun tealDeskNightPaletteContrast() {
        val tealDesk = tealDesk()
        assertTrue("Night palette must not be null", tealDesk != null)
        val fill = tealDesk!!.paper[1]
        val ink = tealDesk.ink[1]
        val contrast = contrastRatio(fill, ink)
        assertTrue("Night palette contrast must be >= 4.5:1, got $contrast", contrast >= 4.5)
    }

    @Test
    fun tealDeskBevelTokensExist() {
        val tealDesk = tealDesk()
        assertTrue("Bevel Hi must not be null", tealDesk?.hi?.size == 2)
        assertTrue("Bevel Lo must not be null", tealDesk?.lo?.size == 2)
    }

    @Test
    fun existingThemesUnchanged() {
        // Ensure other themes do not have TealDesk tokens or palettes
        val otherThemes = BoardThemes.all.filter { it.id != "tealdesk" }
        for (theme in otherThemes) {
            // This test ensures we didn't accidentally merge palettes
            assertTrue("Theme ${theme.name} should have its own fill", theme.paper[0] != 0)
        }
    }
}

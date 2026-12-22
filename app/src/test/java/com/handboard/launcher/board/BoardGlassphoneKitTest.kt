package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Glassphone theme: registered once, with its own look, next to the kits that were there. */
class BoardGlassphoneKitTest {
    @Test
    fun itIsAKitWithDayAndNight() {
        val kit = BoardStyleKits.forTheme("Glassphone")
        assertEquals(BoardStyleKits.GLASSPHONE_ID, kit.id)
        assertNotNull(kit.day); assertNotNull(kit.night)
        assertEquals(KitLook.GLASS, BoardStyleKits.lookOf(kit))
        assertEquals(1, BoardThemes.builtIn.count { it.name == kit.name && it.id == kit.id })
    }

    @Test
    fun theOtherKitsKeepTheirLook() {
        assertEquals(listOf(KitLook.HARD, KitLook.GLOSS, KitLook.RAISED), listOf("Greybox", "Pinstripe", "Teal Desk").map { BoardStyleKits.lookOf(BoardStyleKits.forTheme(it)) })
        assertEquals(KitLook.CURRENT, BoardStyleKits.lookOf(BoardStyleKits.forTheme("Classic")))
    }

    @Test
    fun theThemeAndTheKitUseTheSameColours() {
        val kit = BoardStyleKits.GLASSPHONE; val def = BoardThemes.GLASSPHONE
        assertEquals(listOf(kit.day!!.paper, kit.night!!.paper), def.paper.toList())
        assertEquals(listOf(kit.day!!.ink, kit.night!!.ink), def.ink.toList())
        assertTrue(def.wallNight[1][2] < def.wallDay[1][2])
    }
}

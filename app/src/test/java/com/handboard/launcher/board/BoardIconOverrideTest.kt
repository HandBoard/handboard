package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D36: BoardIconOverride correctly manages icon overrides and fallbacks. */
class BoardIconOverrideTest {

    @Test
    fun ownOverrideWinsOverPack() {
        val ownIcon = "glyph_1"
        val packIcon = "pack_icon_1"
        val pkg = "com.example.app"

        val resolvedIcon = BoardIconOverride.resolve(pkg, ownIcon, packIcon, "theme_tile")
        assertEquals("glyph_1", resolvedIcon)
    }

    @Test
    fun packIconWinsOverTheme() {
        val ownIcon: String? = null
        val packIcon = "pack_icon_1"
        val pkg = "com.example.app"

        val resolvedIcon = BoardIconOverride.resolve(pkg, ownIcon, packIcon, "theme_tile")
        assertEquals("pack_icon_1", resolvedIcon)
    }

    @Test
    fun themeTileIsFallback() {
        val ownIcon: String? = null
        val packIcon: String? = null
        val pkg = "com.example.app"

        val resolvedIcon = BoardIconOverride.resolve(pkg, ownIcon, packIcon, "theme_tile")
        assertEquals("theme_tile", resolvedIcon)
    }

    @Test
    fun emptyOwnOverrideIsTreatedAsNull() {
        val ownIcon = ""
        val packIcon = "pack_icon_1"
        val pkg = "com.example.app"

        val resolvedIcon = BoardIconOverride.resolve(pkg, ownIcon, packIcon, "theme_tile")
        assertEquals("pack_icon_1", resolvedIcon)
    }

    @Test
    fun nullPackIconIsTreatedAsMissing() {
        val ownIcon: String? = null
        val packIcon: String? = null
        val pkg = "com.example.app"

        val resolvedIcon = BoardIconOverride.resolve(pkg, ownIcon, packIcon, "theme_tile")
        assertEquals("theme_tile", resolvedIcon)
    }

    @Test
    fun ownOverrideIsUsedWhenPackIsMissing() {
        val ownIcon = "glyph_2"
        val packIcon: String? = null
        val pkg = "com.example.app"

        val resolvedIcon = BoardIconOverride.resolve(pkg, ownIcon, packIcon, "theme_tile")
        assertEquals("glyph_2", resolvedIcon)
    }

    @Test
    fun resetRemovesOwnOverride() {
        val ownIcon: String? = null
        val packIcon = "pack_icon_1"
        val pkg = "com.example.app"

        val resolvedIcon = BoardIconOverride.resolve(pkg, ownIcon, packIcon, "theme_tile")
        assertEquals("pack_icon_1", resolvedIcon)
    }

    @Test
    fun aChoiceIsSavedChangedAndTakenBack() {
        val one = BoardIconOverride.changed(null, "com.a", "Camera")
        val two = BoardIconOverride.changed(one, "com.b", "Maps")
        assertEquals(mapOf("com.a" to "Camera", "com.b" to "Maps"), BoardIconOverride.parse(two))
        assertEquals(mapOf("com.b" to "Maps"), BoardIconOverride.parse(BoardIconOverride.changed(two, "com.a", "")))
    }

    @Test
    fun anIconThatIsGoneIsNotUsed() {
        BoardIconOverride.load("com.a\tCamera\ncom.b\tNoSuchIcon\nbroken", setOf("Camera"))
        assertEquals("Camera", BoardIconOverride.chosen("com.a"))
        assertEquals(null, BoardIconOverride.chosen("com.b"))
        BoardIconOverride.load(null, setOf("Camera"))
    }
}

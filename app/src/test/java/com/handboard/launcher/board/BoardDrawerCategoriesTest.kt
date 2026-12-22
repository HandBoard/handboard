package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D35: BoardDrawerCategories correctly manages app categorization and overrides. */
class BoardDrawerCategoriesTest {

    @Test
    fun defaultCategoryIsOther() {
        val category = BoardDrawerCategories.defaultCategory()
        assertEquals("Other", category)
    }

    @Test
    fun systemCategoriesAreRecognized() {
        val categories = BoardDrawerCategories.systemCategories()
        assertTrue(categories.contains("Communication"))
        assertTrue(categories.contains("Internet"))
        assertTrue(categories.contains("Media"))
        assertTrue(categories.contains("Games"))
        assertTrue(categories.contains("Tools"))
        assertTrue(categories.contains("Shopping"))
        assertTrue(categories.contains("Other"))
    }

    @Test
    fun manualOverrideWinsOverSystemCategory() {
        val overrides = mapOf("com.example.app" to "Games")
        val systemCategory = "Other"
        val pkg = "com.example.app"

        val finalCategory = BoardDrawerCategories.getCategory(pkg, systemCategory, overrides)
        assertEquals("Games", finalCategory)
    }

    @Test
    fun noOverrideUsesSystemCategory() {
        val overrides = emptyMap<String, String>()
        val systemCategory = "Communication"
        val pkg = "com.example.app"

        val finalCategory = BoardDrawerCategories.getCategory(pkg, systemCategory, overrides)
        assertEquals("Communication", finalCategory)
    }

    @Test
    fun emptyOverridesMap() {
        val overrides = emptyMap<String, String>()
        val systemCategory = "Internet"
        val pkg = "com.example.app"

        val finalCategory = BoardDrawerCategories.getCategory(pkg, systemCategory, overrides)
        assertEquals("Internet", finalCategory)
    }

    @Test
    fun overrideForUnknownPackageIsIgnored() {
        val overrides = mapOf("com.unknown.app" to "Games")
        val systemCategory = "Other"
        val pkg = "com.example.app"

        val finalCategory = BoardDrawerCategories.getCategory(pkg, systemCategory, overrides)
        assertEquals("Other", finalCategory)
    }

    @Test
    fun allAppsTabIsAlwaysFirst() {
        val categories = BoardDrawerCategories.allAppsTab()
        assertEquals("All apps", categories)
    }

    @Test
    fun emptyCategoriesAreHidden() {
        val categories = BoardDrawerCategories.systemCategories()
        val appCategories = mapOf(
            "com.example.app1" to "Communication",
            "com.example.app2" to "Communication"
        )
        val activeCategories = BoardDrawerCategories.getActiveCategories(categories, appCategories)
        assertFalse(activeCategories.contains("Internet"))
        assertFalse(activeCategories.contains("Media"))
        assertFalse(activeCategories.contains("Games"))
        assertFalse(activeCategories.contains("Tools"))
        assertFalse(activeCategories.contains("Shopping"))
        assertFalse(activeCategories.contains("Other"))
        assertTrue(activeCategories.contains("Communication"))
    }

    @Test
    fun activeCategoriesIncludeAllAppsTab() {
        val categories = BoardDrawerCategories.systemCategories()
        val appCategories = mapOf(
            "com.example.app1" to "Communication"
        )
        val activeCategories = BoardDrawerCategories.getActiveCategories(categories, appCategories)
        assertTrue(activeCategories.contains("All apps"))
    }

    @Test
    fun knownAppsLandInTheRightTab() {
        assertEquals("Communication", BoardDrawerCategories.guess("com.google.android.apps.messaging", -1))
        assertEquals("Communication", BoardDrawerCategories.guess("com.google.android.gm", -1))
        assertEquals("Media", BoardDrawerCategories.guess("com.google.android.youtube", 2))
        assertEquals("Internet", BoardDrawerCategories.guess("com.android.chrome", 7))
        assertEquals("Tools", BoardDrawerCategories.guess("com.google.android.deskclock", -1))
        assertEquals("Games", BoardDrawerCategories.guess("com.example.musicgame", 0))
        assertEquals("Other", BoardDrawerCategories.guess("com.example.thing", -1))
    }

    @Test
    fun ownChoicesSurviveSaving() {
        val own = mapOf("com.a" to "Games", "com.b" to "Tools")
        assertEquals(own, BoardDrawerCategories.parseOverrides(BoardDrawerCategories.saveOverrides(own)))
        assertTrue(BoardDrawerCategories.parseOverrides("broken\ncom.c\tNowhere").isEmpty())
    }
}

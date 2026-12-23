package com.handboard.launcher.board

import com.handboard.launcher.board.BoardBadgePlaces.Places
import com.handboard.launcher.board.BoardBadgePlaces.Where
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where notification badges show: Home screen and Dock. */
class BoardBadgePlacesTest {

    @Test
    fun theDefaultsChangeNothing() {
        val p = BoardBadgePlaces.places(emptyMap<String, Any?>())
        assertEquals(Places(), p); assertTrue(BoardBadgePlaces.isDefault(p))
        assertEquals(Places(), BoardBadgePlaces.places(mapOf(BoardBadgePlaces.HOME_KEY to true, BoardBadgePlaces.DOCK_KEY to true)))
        for (w in Where.values()) { assertTrue("$w", BoardBadgePlaces.shows(p, w, true)); assertFalse("$w", BoardBadgePlaces.shows(p, w, false)) }
    }

    @Test
    fun theOldSavedFormLoadsUnchanged() {
        val old: Map<String, Any?> = mapOf("pins" to "com.android.chrome,com.android.camera", "order" to "a:com.google.android.gm|f:Tools", "folders" to "{\"Tools\":[\"com.android.calculator2\"]}", "hidden" to "", "theme" to "Board", "night" to "off", "set:badgeStyle" to "dot", "set:badgeColor" to "#DD0806", "set:dockShow" to true)
        val copy = HashMap(old)
        val p = BoardBadgePlaces.places(old)
        assertEquals(Places(), p); assertTrue(BoardBadgePlaces.isDefault(p)); assertEquals(copy, old)
    }

    @Test
    fun eachSwitchHidesOnlyItsOwnPlace() {
        val noHome = BoardBadgePlaces.places(mapOf(BoardBadgePlaces.HOME_KEY to false))
        assertEquals(Places(home = false, dock = true), noHome); assertFalse(BoardBadgePlaces.isDefault(noHome))
        assertFalse(BoardBadgePlaces.shows(noHome, Where.HOME, true)); assertTrue(BoardBadgePlaces.shows(noHome, Where.DOCK, true))
        val noDock = BoardBadgePlaces.places(mapOf(BoardBadgePlaces.DOCK_KEY to false))
        assertEquals(Places(home = true, dock = false), noDock)
        assertTrue(BoardBadgePlaces.shows(noDock, Where.HOME, true)); assertFalse(BoardBadgePlaces.shows(noDock, Where.DOCK, true))
        val none = BoardBadgePlaces.places(mapOf(BoardBadgePlaces.HOME_KEY to false, BoardBadgePlaces.DOCK_KEY to false))
        for (w in Where.values()) for (has in listOf(true, false)) assertFalse("$w $has", BoardBadgePlaces.shows(none, w, has))
    }

    @Test
    fun unknownValuesFallBackToShown() {
        for (odd in listOf<Any?>(null, 7, listOf("x"), mapOf("a" to 1))) {
            val p = BoardBadgePlaces.places(mapOf(BoardBadgePlaces.HOME_KEY to odd, BoardBadgePlaces.DOCK_KEY to odd))
            assertEquals("$odd", Places(), p)
        }
    }

    @Test
    fun bothRowsExistOnceWithTheirSavedKeys() {
        for ((key, saved) in listOf("bdHome" to BoardBadgePlaces.HOME_KEY, "bdDock" to BoardBadgePlaces.DOCK_KEY)) {
            val rows = BoardSettingsSpec.ROWS.filter { it.key == key }
            assertEquals(key, 1, rows.size); assertEquals(key, true, rows[0].def); assertEquals("set:$key", saved)
        }
    }
}

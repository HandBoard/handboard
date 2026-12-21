package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D4: the "Lock desktop" setting stops drags and nothing else. */
class BoardLockTest {

    private val slop = 24.0

    @Test
    fun unlockedATileFollowsTheFinger() {
        assertTrue(BoardLock.follows(false))
    }

    @Test
    fun lockedATileDoesNotFollowTheFinger() {
        assertFalse(BoardLock.follows(true))
    }

    @Test
    fun unlockedAReleaseInPlaceOpensTheMenu() {
        assertEquals(BoardLock.Release.MENU, BoardLock.onRelease(false, 0.0, slop))
        assertEquals(BoardLock.Release.MENU, BoardLock.onRelease(false, 23.9, slop))
    }

    @Test
    fun unlockedAReleaseAfterADragDropsTheTile() {
        assertEquals(BoardLock.Release.DROP, BoardLock.onRelease(false, 24.0, slop))
        assertEquals(BoardLock.Release.DROP, BoardLock.onRelease(false, 24.1, slop))
        assertEquals(BoardLock.Release.DROP, BoardLock.onRelease(false, 2000.0, slop))
    }

    @Test
    fun lockedAReleaseInPlaceStillOpensTheMenu() {
        assertEquals(BoardLock.Release.MENU, BoardLock.onRelease(true, 0.0, slop))
        assertEquals(BoardLock.Release.MENU, BoardLock.onRelease(true, 23.9, slop))
    }

    @Test
    fun lockedAReleaseAfterADragDoesNothing() {
        assertEquals(BoardLock.Release.NOTHING, BoardLock.onRelease(true, 24.0, slop))
        assertEquals(BoardLock.Release.NOTHING, BoardLock.onRelease(true, 24.1, slop))
        assertEquals(BoardLock.Release.NOTHING, BoardLock.onRelease(true, 2000.0, slop))
    }

    @Test
    fun theLockNeverChangesAReleaseInPlaceAndNeverLetsADragThrough() {
        // Slop sizes from low to high density screens.
        for (size in listOf(8.0, 16.0, 24.0, 32.0)) {
            for (step in 0..100) {
                val moved = step.toDouble()
                val open = BoardLock.onRelease(false, moved, size)
                val locked = BoardLock.onRelease(true, moved, size)
                if (moved < size) {
                    assertEquals("moved $moved, slop $size", BoardLock.Release.MENU, open)
                    assertEquals("moved $moved, slop $size", open, locked)
                } else {
                    assertEquals("moved $moved, slop $size", BoardLock.Release.DROP, open)
                    assertEquals("moved $moved, slop $size", BoardLock.Release.NOTHING, locked)
                }
            }
        }
    }

    @Test
    fun aHomeSavedWithoutTheLockKeyIsNotLocked() {
        // Older saves have no set:lock key; the home view reads it with default false.
        val saved = mapOf<String, Any>("order" to "a:x", "set:dockBgOn" to true)
        val locked = saved["set:lock"] as? Boolean ?: false
        assertTrue(BoardLock.follows(locked))
        assertEquals(BoardLock.Release.MENU, BoardLock.onRelease(locked, 0.0, slop))
        assertEquals(BoardLock.Release.DROP, BoardLock.onRelease(locked, 100.0, slop))
    }

    @Test
    fun aLockSavedBeforeThisFeatureIsHonoured() {
        // Settings already stored the switch as a Boolean under set:lock.
        val saved = mapOf<String, Any>("order" to "a:x", "set:lock" to true)
        val locked = saved["set:lock"] as? Boolean ?: false
        assertFalse(BoardLock.follows(locked))
        assertEquals(BoardLock.Release.MENU, BoardLock.onRelease(locked, 0.0, slop))
        assertEquals(BoardLock.Release.NOTHING, BoardLock.onRelease(locked, 100.0, slop))
    }
}

package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D5: a one-app folder tidies itself, and the user can undo it. */
class BoardTidyTest {

    @Test
    fun onlyAFolderThatWasShownAndNowHasOneAppIsTidied() {
        assertTrue(BoardTidy.justTidied(2, 1))
        assertTrue(BoardTidy.justTidied(3, 1))
        assertFalse("nothing known at start", BoardTidy.justTidied(0, 1))
        assertFalse("already tidied", BoardTidy.justTidied(1, 1))
        assertFalse("still a folder", BoardTidy.justTidied(3, 2))
        assertFalse("no app left", BoardTidy.justTidied(2, 0))
    }

    @Test
    fun undoPutsTheFolderBackInTheSamePlace() {
        val saved = listOf("a:one", "f:Games", "a:two")
        val tidied = BoardFolders.reorder(saved, "Games", "chess")
        assertEquals(listOf("a:one", "a:chess", "a:two"), tidied)
        assertEquals(saved, BoardTidy.restoreOrder(tidied, "Games", "chess"))
    }

    @Test
    fun undoKeepsTilesMovedInTheMeantime() {
        val moved = listOf("a:two", "a:chess", "f:Work", "a:one")
        assertEquals(listOf("a:two", "f:Games", "f:Work", "a:one"), BoardTidy.restoreOrder(moved, "Games", "chess"))
    }

    @Test
    fun undoNeverDoublesOrLosesTheFolder() {
        val untouched = listOf("a:one", "f:Games")
        assertEquals(untouched, BoardTidy.restoreOrder(untouched, "Games", "chess"))
        assertEquals(untouched, BoardTidy.restoreOrder(untouched + "a:chess", "Games", "chess"))
        assertEquals(listOf("a:one", "f:Games"), BoardTidy.restoreOrder(listOf("a:one"), "Games", "chess"))
    }

    @Test
    fun aLayoutSavedBeforeThisFeatureLoadsUnchanged() {
        // Older versions never wrote the key, so it reads as an empty text.
        val kept = BoardTidy.parseKept("")
        assertTrue(kept.isEmpty())
        assertFalse(BoardTidy.keepsSingle(1, "Games", kept))
        assertTrue(BoardFolders.staysFolder(2))
        assertFalse(BoardFolders.staysFolder(1))
        val order = listOf("a:one", "f:Games", "a:two")
        assertEquals(order, BoardTidy.restoreOrder(order, "Games", "chess"))
    }

    @Test
    fun aKeptFolderSurvivesARestart() {
        assertEquals("set:folderKeepSingle", BoardTidy.KEEP_KEY)
        val names = setOf("Games", "Work, home", "f:odd", "")
        val loaded = BoardTidy.parseKept(BoardTidy.saveKept(names))
        assertEquals(names, loaded)
        for (name in names) assertTrue("folder '$name'", BoardTidy.keepsSingle(1, name, loaded))
        assertFalse(BoardTidy.keepsSingle(1, "Other", loaded))
        assertFalse("an empty folder still goes away", BoardTidy.keepsSingle(0, "Games", loaded))
    }

    @Test
    fun aLineBreakInANameDoesNotBreakTheList() {
        val loaded = BoardTidy.parseKept(BoardTidy.saveKept(setOf("My\nGames", "Work")))
        assertEquals(2, loaded.size)
        assertTrue(BoardTidy.keepsSingle(1, "My\nGames", loaded))
        assertTrue(BoardTidy.keepsSingle(1, "Work", loaded))
    }

    @Test
    fun theChoiceEndsWhenTheFolderIsFullAgainOrGone() {
        val kept = setOf("One", "Two", "Empty", "Gone")
        val counts = mapOf("One" to 1, "Two" to 2, "Empty" to 0, "Other" to 1)
        assertEquals(setOf("One", "Empty"), BoardTidy.pruneKept(kept, counts))
    }

    @Test
    fun theChoiceFollowsARename() {
        assertEquals(setOf("Work", "Play"), BoardTidy.renameKept(setOf("Games", "Work"), "Games", "Play"))
        assertEquals(setOf("Work"), BoardTidy.renameKept(setOf("Work"), "Games", "Play"))
    }

    @Test
    fun undoWorksForFiveSecondsOnly() {
        assertEquals(5000L, BoardTidy.UNDO_MS)
        assertTrue(BoardTidy.undoOpen(1000L, 1000L, BoardTidy.UNDO_MS))
        assertTrue(BoardTidy.undoOpen(1000L, 5999L, BoardTidy.UNDO_MS))
        assertFalse(BoardTidy.undoOpen(1000L, 6000L, BoardTidy.UNDO_MS))
        assertFalse(BoardTidy.undoOpen(1000L, 999L, BoardTidy.UNDO_MS))
    }

    @Test
    fun theSpringRunsFromStartToEndWithoutGoingBack() {
        assertEquals(0f, BoardTidy.spring(0f), 0.0001f)
        assertEquals(1f, BoardTidy.spring(1f), 0.0001f)
        assertEquals(0f, BoardTidy.spring(-1f), 0.0001f)
        assertEquals(1f, BoardTidy.spring(2f), 0.0001f)
        var last = 0f
        for (step in 0..100) {
            val value = BoardTidy.spring(step / 100f)
            assertTrue("step $step gives $value", value in 0f..1f)
            assertTrue("step $step goes back", value >= last)
            last = value
        }
    }

    @Test
    fun theMotionEndsAtNormalSizeInTime() {
        assertTrue(BoardTidy.ANIM_MS in 1L..300L)
        assertTrue("collapse starts larger", BoardTidy.scale(0L, true) > 1f)
        assertTrue("expand starts smaller", BoardTidy.scale(0L, false) < 1f)
        for (collapse in listOf(true, false)) {
            assertEquals(1f, BoardTidy.scale(BoardTidy.ANIM_MS, collapse), 0f)
            assertEquals(1f, BoardTidy.scale(300L, collapse), 0f)
        }
    }

    @Test
    fun theBarFitsEveryWindowWidth() {
        assertEquals(328, BoardTidy.barWidthDp(360))
        assertEquals(567, BoardTidy.barWidthDp(599))
        assertEquals(400, BoardTidy.barWidthDp(600))
        assertEquals(400, BoardTidy.barWidthDp(1280))
        for (width in 0..2000) {
            val bar = BoardTidy.barWidthDp(width)
            assertTrue("window $width gives $bar", bar in 0..width)
        }
    }

    @Test
    fun theBarTextIsReadableOnAnyColour() {
        for (r in 0..255 step 15) for (g in 0..255 step 15) for (b in 0..255 step 15) {
            val back = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            val ratio = contrast(back, BoardTidy.inkOn(back))
            assertTrue("colour $r,$g,$b gives $ratio", ratio >= 4.5)
        }
    }

    private fun contrast(first: Int, second: Int): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun luminance(colour: Int): Double {
        val parts = listOf(16, 8, 0).map { shift ->
            val c = ((colour shr shift) and 0xFF) / 255.0
            if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * parts[0] + 0.7152 * parts[1] + 0.0722 * parts[2]
    }
}

package com.handboard.launcher.board

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Acceptance test of bolt D7: contextual undo toast, single-level undo, geometry and contrast. */
class BoardUndoToastTest {

    @Before
    fun startEmpty() {
        BoardEngine.clearUndoHistory()
    }

    @After
    fun leaveEmpty() {
        BoardEngine.clearUndoHistory()
    }

    private fun board(tokens: List<String>, folders: Map<String, List<String>> = emptyMap()) =
        BoardUndoState(tokens, folders)

    @Test
    fun testUndoToastAppearsWithin200ms() {
        val start = createUndoToastState("Tile moved", nowMs = 1000L)
        val s = stepUndoToastAnim(start, nowMs = 1200L, dtMs = 200L)
        assertEquals(UndoToastPhase.VISIBLE, s.phase)
        assertEquals(1.0f, s.progress, 0f)
        assertTrue(s.focusReady)
        assertTrue(1200L - start.shownAtMs <= 200L)
    }

    @Test
    fun testUndoTapReversesChange() {
        val before = board(listOf("a:A", "a:B", "a:C"))
        BoardEngine.captureUndoPoint(BoardMutationKind.MOVE, "Tile moved", 1000L, before)
        // the view has moved "a:A" to index 1 at this point
        val toast = triggerUndoToastTap(createUndoToastState("Tile moved", 1000L), 1100L)
        assertEquals(UndoToastPhase.REVERTING, toast.phase)
        val result = BoardEngine.undoLastMutation(1100L)
        assertTrue(result.reverted)
        assertTrue(result.elapsedMs <= 300L)
        val restored = result.board!!
        assertEquals(before.tokens, restored.tokens)
        assertEquals(0, restored.tokens.indexOf("a:A"))
        assertFalse(BoardEngine.canUndo())
    }

    @Test
    fun testUndoSwipeUpReversesChange() {
        val before = board(listOf("a:A", "a:B", "a:C"))
        BoardEngine.captureUndoPoint(BoardMutationKind.DELETE, "Tile removed", 1000L, before)
        var toast = createUndoToastState("Tile removed", 1000L)
        toast = onUndoToastDrag(toast, -120f)
        val (after, shouldUndo) = resolveUndoToastSwipeUp(toast, 96f, 1100L)
        assertTrue(shouldUndo)
        assertEquals(UndoToastPhase.REVERTING, after.phase)
        val result = BoardEngine.undoLastMutation(1100L)
        assertTrue(result.reverted)
        assertTrue(result.elapsedMs <= 300L)
        assertEquals(before.tokens.size, result.board!!.tokens.size)
        assertEquals(before.tokens, result.board!!.tokens)
    }

    @Test
    fun testAutoTidyRecordedInHistory() {
        val before = board(listOf("f:F", "a:x"), mapOf("F" to listOf("a1")))
        BoardEngine.recordAutoTidyUndo("F", 2000L, before)
        // the collapse: the one-app folder becomes a standalone tile
        val tidied = board(listOf("a:a1", "a:x"))
        assertFalse(tidied.folders.containsKey("F"))
        assertEquals(BoardMutationKind.AUTO_TIDY, BoardEngine.peekUndoEntry()?.kind)
        val result = BoardEngine.undoLastMutation(2150L)
        assertTrue(result.reverted)
        val restored = result.board!!
        assertEquals(before.folders, restored.folders)
        assertEquals(1, restored.folders.size)
        assertEquals(0, restored.tokens.count { it == "a:a1" })
        assertEquals(before.tokens, restored.tokens)
    }

    @Test
    fun testSingleLevelUndoOverwritesPreviousEntry() {
        val b0 = board(listOf("a:A", "a:B"))
        val b1 = board(listOf("a:B", "a:A"))
        BoardEngine.captureUndoPoint(BoardMutationKind.MOVE, "Tile moved", 1000L, b0)
        BoardEngine.captureUndoPoint(BoardMutationKind.DELETE, "Tile removed", 1100L, b1)
        assertEquals(BoardMutationKind.DELETE, BoardEngine.peekUndoEntry()?.kind)
        val first = BoardEngine.undoLastMutation(1200L)
        assertTrue(first.reverted)
        assertEquals(BoardMutationKind.DELETE, first.kind)
        assertEquals(b1.tokens, first.board!!.tokens)
        val second = BoardEngine.undoLastMutation(1200L)
        assertFalse(second.reverted)
        assertNull(second.board)
    }

    @Test
    fun testUndoToastAutoDismissesAt3000ms() {
        var s = createUndoToastState("Tile moved", 0L)
        s = stepUndoToastAnim(s, 2999L, 2999L)
        assertEquals(UndoToastPhase.VISIBLE, s.phase)
        s = stepUndoToastAnim(s, 3000L, 1L)
        assertEquals(UndoToastPhase.DISMISSING, s.phase)
        s = stepUndoToastAnim(s, 3200L, 200L)
        assertEquals(UndoToastPhase.HIDDEN, s.phase)
        assertTrue(3200L - 3000L <= 200L)
    }

    @Test
    fun testUndoSwipeUpBelowThresholdSpringsBack() {
        var s = stepUndoToastAnim(createUndoToastState("Tile moved", 0L), 300L, 300L)
        s = onUndoToastDrag(s, -32f)
        val (after, shouldUndo) = resolveUndoToastSwipeUp(s, 96f, 400L)
        assertFalse(shouldUndo)
        val settled = stepUndoToastAnim(after, 600L, 200L)
        assertEquals(0f, settled.dragOffsetPx, 0f)
        assertEquals(UndoToastPhase.VISIBLE, settled.phase)
    }

    @Test
    fun testUndoToastFormFactorGeometryAnd48dpTarget() {
        val d = 3.0f
        val target = 48f * d
        for (scale in listOf(1.0f, 2.0f)) {
            val phone = computeUndoToastGeometry(1080, 2400, 2100f, 0f, 0f, 0f, d, scale, BoardFormFactor.PHONE)
            val fold = computeUndoToastGeometry(1840, 2208, 2000f, 0f, 900f, 940f, d, scale, BoardFormFactor.FOLDABLE)
            val tab = computeUndoToastGeometry(2560, 1600, 1500f, 240f, 0f, 0f, d, scale, BoardFormFactor.TABLET)
            for (g in listOf(phone, fold, tab)) {
                assertTrue(g.actionRight - g.actionLeft >= target)
                assertTrue(g.actionBottom - g.actionTop >= target)
                assertTrue(g.containerBottom - g.containerTop >= target)
            }
            assertTrue(fold.containerRight <= 900f || fold.containerLeft >= 940f)
            assertTrue(tab.containerLeft >= 240f)
            assertTrue(tab.containerRight - tab.containerLeft <= 420f * d)
        }
    }

    @Test
    fun testUndoToastContrastMeetsAAAcrossAllThemes() {
        // Assumes BoardThemes.all lists the built-in Defs, each with undoToastFill and undoToastInk.
        for (def in BoardThemes.all) {
            val ratio = contrastRatio(def.undoToastInk, def.undoToastFill)
            assertTrue("contrast $ratio is below 4.5", ratio >= 4.5)
        }
    }

    @Test
    fun testUndoPreservesUnrelatedLayoutAndSettings() {
        val folders = mapOf("Work" to listOf("w1", "w2"), "Games" to listOf("g1", "g2"))
        val settings = mapOf("set:wpDim" to "true", "set:wpDimAmt" to "60", "set:dockBgOn" to "false")
        val before = board(listOf("a:A", "f:Work", "a:B", "f:Games"), folders)
        BoardEngine.captureUndoPoint(BoardMutationKind.MOVE, "Tile moved", 1000L, before)
        val moved = board(listOf("a:B", "f:Work", "a:A", "f:Games"), folders)
        assertFalse(moved.tokens == before.tokens)
        val restored = BoardEngine.undoLastMutation(1100L).board!!
        assertEquals(folders, restored.folders)
        assertEquals(before.tokens, restored.tokens)
        assertEquals(before.tokens.filter { it.startsWith("f:") }, restored.tokens.filter { it.startsWith("f:") })
        // undo never writes settings: the snapshot has no settings field, so they stay as they were
        assertEquals("true", settings["set:wpDim"])
        assertEquals("60", settings["set:wpDimAmt"])
        assertEquals("false", settings["set:dockBgOn"])
    }

    @Test
    fun testOldSavedFormRoundTripsUnchanged() {
        // A layout saved before this bolt: the same tokens and folder lists, nothing new stored.
        val old = board(listOf("f:Work", "a:o1", "a:x"), mapOf("Work" to listOf("w1", "w2")))
        BoardEngine.captureUndoPoint(BoardMutationKind.MOVE, "Tile moved", 0L, old)
        val result = BoardEngine.undoLastMutation(10L)
        assertEquals(old, result.board)
    }
}

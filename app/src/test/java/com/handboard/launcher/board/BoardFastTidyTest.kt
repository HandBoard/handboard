package com.handboard.launcher.board

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Acceptance test of bolt D6: repeated folder tidy, independent undo, the tidy spring and the undo bar. */
class BoardFastTidyTest {

    @Before
    fun startEmpty() {
        BoardFolders.clearTidyStack()
        BoardFolders.load(emptyMap(), emptyList())
    }

    @After
    fun leaveEmpty() {
        BoardFolders.clearTidyStack()
        BoardFolders.load(emptyMap(), emptyList())
    }

    private fun loadTwoFolders() {
        BoardFolders.load(
            mapOf("A" to listOf("a1", "a2"), "B" to listOf("b1", "b2")),
            listOf("f:A", "a:x", "f:B")
        )
    }

    @Test
    fun testAutoTidyTriggerOnSingleAppRemaining() {
        loadTwoFolders()
        assertFalse(BoardFolders.isAutoTidyPending("A"))
        assertTrue(BoardFolders.removeApp("A", "a1"))
        // Already true when removeApp returns: no timer and no waiting.
        assertTrue(BoardFolders.isAutoTidyPending("A"))
        assertFalse(BoardFolders.isAutoTidyPending("B"))
        assertEquals(listOf("a:a2", "a:x", "f:B"), BoardFolders.order())
    }

    @Test
    fun aFolderWithTwoAppsLeftIsNotTidied() {
        BoardFolders.load(mapOf("A" to listOf("a1", "a2", "a3")), listOf("f:A"))
        assertFalse(BoardFolders.removeApp("A", "a1"))
        assertFalse(BoardFolders.isAutoTidyPending("A"))
        assertEquals(0, BoardFolders.getTidyStack().size)
        assertEquals(listOf("f:A"), BoardFolders.order())
    }

    @Test
    fun testSequentialTidyStacking() {
        BoardFolders.load(
            mapOf("A" to listOf("a1", "a2"), "B" to listOf("b1", "b2"), "C" to listOf("c1", "c2")),
            listOf("f:A", "f:B", "f:C")
        )
        assertTrue(BoardFolders.removeApp("A", "a1"))
        assertTrue(BoardFolders.removeApp("B", "b1"))
        assertTrue(BoardFolders.removeApp("C", "c1"))
        assertEquals(3, BoardFolders.getTidyStack().size)
        assertEquals(listOf("A", "B", "C"), BoardFolders.getTidyStack().map { it.folderId })
        assertEquals(listOf("a:a2", "a:b2", "a:c2"), BoardFolders.order())
    }

    @Test
    fun testUndoRestoresSpecificState() {
        loadTwoFolders()
        BoardFolders.removeApp("A", "a1")
        BoardFolders.removeApp("B", "b1")
        assertTrue(BoardFolders.undoLastTidy())
        assertEquals(listOf("b1", "b2"), BoardFolders.folders()["B"])
        assertFalse(BoardFolders.isAutoTidyPending("B"))
        assertTrue(BoardFolders.isAutoTidyPending("A"))
        assertEquals(1, BoardFolders.getTidyStack().size)
        assertEquals(listOf("a:a2", "a:x", "f:B"), BoardFolders.order())
    }

    @Test
    fun undoingEverythingGivesTheFirstLayoutBack() {
        loadTwoFolders()
        BoardFolders.removeApp("A", "a1")
        BoardFolders.removeApp("B", "b1")
        assertTrue(BoardFolders.undoLastTidy())
        assertTrue(BoardFolders.undoLastTidy())
        assertFalse(BoardFolders.undoLastTidy())
        assertEquals(listOf("f:A", "a:x", "f:B"), BoardFolders.order())
        assertEquals(listOf("a1", "a2"), BoardFolders.folders()["A"])
    }

    @Test
    fun undoKeepsIconsTheUserMovedAfterTheTidy() {
        loadTwoFolders()
        BoardFolders.removeApp("A", "a1")
        BoardFolders.removeApp("B", "b1")
        BoardFolders.load(BoardFolders.folders(), listOf("a:b2", "a:x", "a:a2", "a:b1", "a:a1"))
        assertTrue(BoardFolders.undoLastTidy())
        assertEquals(listOf("f:B", "a:x", "a:a2", "a:a1"), BoardFolders.order())
    }

    @Test
    fun undoNeverTakesAnAppOutOfAnotherFolder() {
        loadTwoFolders()
        BoardFolders.removeApp("B", "b1")
        val folders = mapOf("A" to listOf("a1", "a2", "b1"), "B" to listOf("b2"))
        val order = listOf("f:A", "a:x", "a:b2")
        BoardFolders.load(folders, order)
        assertFalse(BoardFolders.undoLastTidy())
        assertEquals(folders, BoardFolders.folders())
        assertEquals(order, BoardFolders.order())
    }

    @Test
    fun appsThatAreNotShownDoNotCountButAreKept() {
        BoardFolders.load(mapOf("A" to listOf("a1", "a2", "hidden")), listOf("f:A"), setOf("hidden"))
        assertTrue(BoardFolders.removeApp("A", "a1"))
        assertTrue(BoardFolders.isAutoTidyPending("A"))
        assertEquals(listOf("a2", "hidden"), BoardFolders.folders()["A"])
        assertTrue(BoardFolders.undoLastTidy())
        assertEquals(listOf("a1", "a2", "hidden"), BoardFolders.folders()["A"])
    }

    @Test
    fun aHomeSavedBeforeThisFeatureLoadsUnchanged() {
        // Older saves hold only folders and order; a tidied folder is kept with its one app.
        val folders = mapOf("Work" to listOf("w1", "w2"), "Old" to listOf("o1"))
        val order = listOf("a:o1", "f:Work", "a:x")
        BoardFolders.load(folders, order)
        assertEquals(folders, BoardFolders.folders())
        assertEquals(order, BoardFolders.order())
        assertTrue(BoardFolders.isAutoTidyPending("Old"))
        assertFalse(BoardFolders.undoLastTidy())
        assertEquals(order, BoardFolders.order())
    }

    @Test
    fun testUndoPerformance() {
        val ids = (1..10).map { "F$it" }
        BoardFolders.load(ids.associateWith { listOf(it + "p", it + "q") }, ids.map { "f:$it" })
        for (id in ids) assertTrue(BoardFolders.removeApp(id, id + "p"))
        for (i in 1..10) {
            val start = System.nanoTime()
            assertTrue(BoardFolders.undoLastTidy())
            val ms = (System.nanoTime() - start) / 1_000_000
            assertTrue("undo $i took $ms ms", ms <= 300)
        }
        assertEquals(ids.map { "f:$it" }, BoardFolders.order())
    }

    @Test
    fun theSpringEndsWithin300Ms() {
        val spring = BoardTidySpring()
        spring.start(1f, 0f, 1000L)
        assertTrue(spring.step(1100L))
        assertTrue(spring.value > 0f && spring.value < 1f)
        assertTrue(spring.step(1290L))
        assertTrue(spring.value < 0.01f)
        assertFalse(spring.step(1300L))
        assertEquals(0f, spring.value, 0f)
        assertFalse(spring.running)
    }

    @Test
    fun theSpringTurnsRoundWithoutAJump() {
        val spring = BoardTidySpring()
        spring.start(1f, 0f, 0L)
        spring.step(60L)
        val before = spring.value
        spring.retarget(1f, 60L)
        assertEquals(before, spring.value, 0.0001f)
        assertTrue(spring.step(61L))
        assertEquals(before, spring.value, 0.05f)
        assertFalse(spring.step(360L))
        assertEquals(1f, spring.value, 0f)
    }

    @Test
    fun theUndoBarFitsEveryLeafAndIsAtLeast48Dp() {
        assertEquals(328f, BoardUndoPlace.width(360f), 0.01f)
        assertEquals(420f, BoardUndoPlace.width(800f), 0.01f)
        assertEquals(16f, BoardUndoPlace.left(0f, 360f, 328f), 0.01f)
        assertEquals(590f, BoardUndoPlace.left(400f, 1200f, 420f), 0.01f)
        assertEquals(48f, BoardUndoPlace.height(19f), 0.01f)
        assertEquals(84f, BoardUndoPlace.height(60f), 0.01f)
    }

    @Test
    fun theUndoBarSaysWhatADoubleTapDoes() {
        assertEquals("Folder, 1 app, double-tap to expand", BoardUndoPlace.LABEL)
    }
}

package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D32: BoardEditMode correctly manages selection and undo. */
class BoardEditModeTest {

    @Test
    fun initialEditModeIsInactive() {
        val state = BoardEditMode.State()
        assertFalse(state.isActive)
        assertTrue(state.selected.isEmpty())
        assertTrue(state.undoStack.isEmpty())
    }

    @Test
    fun toggleEditModeActivatesAndDeactivates() {
        val state = BoardEditMode.State()
        state.toggleActive()
        assertTrue(state.isActive)
        state.toggleActive()
        assertFalse(state.isActive)
    }

    @Test
    fun selectAndDeselectTile() {
        val state = BoardEditMode.State()
        state.toggleActive()
        state.select("pkg1")
        assertEquals(1, state.selected.size)
        assertTrue(state.selected.contains("pkg1"))

        state.select("pkg1") // Deselect
        assertTrue(state.selected.isEmpty())
    }

    @Test
    fun selectMultipleTiles() {
        val state = BoardEditMode.State()
        state.toggleActive()
        state.select("pkg1")
        state.select("pkg2")
        state.select("pkg3")
        assertEquals(3, state.selected.size)
        assertTrue(state.selected.contains("pkg1"))
        assertTrue(state.selected.contains("pkg2"))
        assertTrue(state.selected.contains("pkg3"))
    }

    @Test
    fun undoGroupMoveRestoresOrder() {
        val state = BoardEditMode.State()
        state.toggleActive()
        val initialOrder = listOf("a:pkg1", "a:pkg2", "a:pkg3")
        state.recordMove(initialOrder, listOf("a:pkg1", "a:pkg3", "a:pkg2"))
        assertTrue(state.canUndo())

        val restoredOrder = state.undo()
        assertNotNull(restoredOrder)
        assertEquals(initialOrder, restoredOrder)
        assertFalse(state.canUndo())
    }

    @Test
    fun undoStackLimitsSize() {
        val state = BoardEditMode.State()
        state.toggleActive()
        val initialOrder = mutableListOf("a:pkg1", "a:pkg2", "a:pkg3")
        for (i in 1..10) {
            val newOrder = initialOrder.shuffled()
            state.recordMove(initialOrder, newOrder)
            initialOrder.clear()
            initialOrder.addAll(newOrder)
        }
        // Undo stack should not exceed MAX_UNDO
        assertTrue(state.undoStack.size <= BoardEditMode.MAX_UNDO)
    }

    @Test
    fun aGroupMovesTogetherAndKeepsItsOrder() {
        val leaves = listOf(listOf("a", "b", "c", "d"), listOf("e", "f"))
        val moved = BoardEditMode.moveGroup(leaves, 1, "f") { it in setOf("d", "a") }
        assertEquals(listOf(listOf("b", "c"), listOf("e", "a", "d", "f")), moved)
    }

    @Test
    fun aFullPageHandsTilesOnAndLosesNone() {
        val leaves = listOf(listOf("x", "y"), (1..20).map { "$it" })
        val moved = BoardEditMode.moveGroup(leaves, 1, null) { it == "x" || it == "y" }
        assertTrue(moved.all { it.size <= BoardPageLayout.LEAF_SIZE })
        assertEquals(leaves.flatten().toSet(), moved.flatten().toSet())
        assertEquals(22, moved.flatten().size)
    }

    @Test
    fun aGroupCanGoToAPageThatIsStillEmpty() {
        assertEquals(listOf(listOf("b"), emptyList(), listOf("a")), BoardEditMode.moveGroup(listOf(listOf("a", "b")), 2, null) { it == "a" })
    }

    @Test
    fun onlyAppsBecomeAFolder() {
        assertTrue(BoardEditMode.canFolder(listOf("a:1", "a:2")))
        assertFalse(BoardEditMode.canFolder(listOf("a:1")))
        assertFalse(BoardEditMode.canFolder(listOf("a:1", "f:Games")))
        assertFalse(BoardEditMode.canFolder((1..13).map { "a:$it" }))
    }
}

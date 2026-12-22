package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D57: the pure rules behind the Pages window. */
class BoardPageLayoutTest {

    private val abc = listOf(listOf("a:one"), listOf("a:two"), listOf("f:Games"))

    @Test
    fun oldSavedFormIsCutIntoPages() {
        val order = listOf("a:1", "a:2", "a:3", "a:4", "a:5")
        val pages = BoardPageLayout.pagesFromSaved(null, order, 2)
        assertEquals(listOf(listOf("a:1", "a:2"), listOf("a:3", "a:4"), listOf("a:5")), pages)
        assertEquals(order, BoardPageLayout.flatten(pages))
    }

    @Test
    fun emptyOrderGivesOneEmptyPage() {
        val pages = BoardPageLayout.pagesFromSaved("", emptyList(), 4)
        assertEquals(1, pages.size)
        assertTrue(pages[0].isEmpty())
    }

    @Test
    fun encodeAndDecodeKeepEmptyPages() {
        val pages = listOf(listOf("a:x", "f:Y"), emptyList(), listOf("a:z"), emptyList())
        val text = BoardPageLayout.encode(pages)
        val back = BoardPageLayout.pagesFromSaved(text, BoardPageLayout.flatten(pages), 3)
        assertEquals(pages, back)
    }

    @Test
    fun moveUpMovesTheItemsOfThePageAndLosesNone() {
        val moved = BoardPageLayout.moveUp(abc, 1)
        assertEquals(listOf(listOf("a:two"), listOf("a:one"), listOf("f:Games")), moved)
        assertEquals(BoardPageLayout.flatten(abc).toSet(), BoardPageLayout.flatten(moved).toSet())
        assertEquals(3, BoardPageLayout.flatten(moved).size)
    }

    @Test
    fun moveDownMovesTheItemsOfThePageAndLosesNone() {
        val moved = BoardPageLayout.moveDown(abc, 0)
        assertEquals(listOf(listOf("a:two"), listOf("a:one"), listOf("f:Games")), moved)
        assertEquals(BoardPageLayout.flatten(abc).toSet(), BoardPageLayout.flatten(moved).toSet())
    }

    @Test
    fun movesAtTheEdgesChangeNothing() {
        assertEquals(abc, BoardPageLayout.moveUp(abc, 0))
        assertEquals(abc, BoardPageLayout.moveDown(abc, 2))
        assertEquals(abc, BoardPageLayout.moveUp(abc, 9))
        assertEquals(abc, BoardPageLayout.moveDown(abc, -1))
    }

    @Test
    fun aPageWithAppsCannotBeDeleted() {
        assertFalse(BoardPageLayout.canDelete(abc, 0))
        assertEquals(abc, BoardPageLayout.delete(abc, 0))
        assertEquals(3, BoardPageLayout.flatten(BoardPageLayout.delete(abc, 1)).size)
    }

    @Test
    fun anEmptyPageCanBeDeletedAndUndoPutsItBack() {
        val pages = listOf(listOf("a:one"), emptyList(), listOf("a:two"))
        assertTrue(BoardPageLayout.canDelete(pages, 1))
        val gone = BoardPageLayout.delete(pages, 1)
        assertEquals(listOf(listOf("a:one"), listOf("a:two")), gone)
        assertEquals(pages, BoardPageLayout.undoDelete(gone, 1))
    }

    @Test
    fun theOnlyPageCannotBeDeleted() {
        val one = listOf<List<String>>(emptyList())
        assertFalse(BoardPageLayout.canDelete(one, 0))
        assertEquals(one, BoardPageLayout.delete(one, 0))
    }

    @Test
    fun addPageAppendsOneEmptyPage() {
        val more = BoardPageLayout.addPage(abc)
        assertEquals(4, more.size)
        assertTrue(more[3].isEmpty())
        assertEquals(abc, more.take(3))
        assertEquals("Page 4", BoardPageLayout.rowLabel(3))
    }

    @Test
    fun savedPagesAreReconciledWithTheOrderAndNothingIsLost() {
        val text = BoardPageLayout.encode(listOf(listOf("a:old", "a:keep"), emptyList()))
        val order = listOf("a:keep", "a:fresh")
        val pages = BoardPageLayout.pagesFromSaved(text, order, 4)
        val flat = BoardPageLayout.flatten(pages)
        assertEquals(order.toSet(), flat.toSet())
        assertEquals(2, flat.size)
        assertFalse(flat.contains("a:old"))
    }

    @Test
    fun theDefaultPageFollowsItsPage() {
        assertEquals(0, BoardPageLayout.defaultAfterMove(1, 1, 0))
        assertEquals(1, BoardPageLayout.defaultAfterMove(0, 1, 0))
        assertEquals(2, BoardPageLayout.defaultAfterMove(2, 0, 1))
        assertEquals(1, BoardPageLayout.defaultAfterMove(2, 1, 2))
    }

    @Test
    fun theDefaultPageStaysValidAfterDeleteAndInsert() {
        assertEquals(1, BoardPageLayout.defaultAfterDelete(2, 0))
        assertEquals(1, BoardPageLayout.defaultAfterDelete(1, 3))
        assertEquals(0, BoardPageLayout.defaultAfterDelete(0, 0))
        assertEquals(3, BoardPageLayout.defaultAfterInsert(2, 1))
        assertEquals(1, BoardPageLayout.defaultAfterInsert(1, 2))
        assertEquals(2, BoardPageLayout.clampDefault(9, 3))
        assertEquals(0, BoardPageLayout.clampDefault(-4, 3))
        assertEquals(0, BoardPageLayout.clampDefault(5, 0))
    }

    @Test
    fun theSettingsRowAndTheSavedKeyHaveOwnNames() {
        assertEquals("homePages", BoardPageLayout.ROW_KEY)
        assertEquals("Pages", BoardPageLayout.ROW_TITLE)
        assertEquals("set:homePageList", BoardPageLayout.SAVED_KEY)
    }

    @Test
    fun aFullLeafSpillsAndNothingIsLost() {
        val all = (1..45).map { "a:$it" }
        val leaves = BoardPageLayout.fit(listOf(all, listOf("a:x")), 20)
        assertTrue(leaves.all { it.size <= 20 })
        assertEquals((all + "a:x"), leaves.flatten())
    }

    @Test
    fun aNewAppFollowsItsNeighbourAndTwinFoldersBothStay() {
        val text = BoardPageLayout.encode(listOf(listOf("a:1", "f:Folder"), listOf("f:Folder", "a:2")))
        val pages = BoardPageLayout.pagesFromSaved(text, listOf("a:1", "f:Folder", "f:Folder", "a:2", "a:new"), 20)
        assertEquals(listOf(listOf("a:1", "f:Folder"), listOf("f:Folder", "a:2", "a:new")), pages)
    }

    @Test
    fun aPageIsOneLeafOnASmallScreenAndTwoOnAWideOne() {
        val leaves = listOf(listOf("a:1"), listOf("a:2"), listOf("a:3"))
        assertEquals(3, BoardPageLayout.grouped(leaves, 1).size)
        val wide = BoardPageLayout.grouped(leaves, 2)
        assertEquals(2, wide.size)
        assertTrue(wide.all { it.size == 2 })
    }
}

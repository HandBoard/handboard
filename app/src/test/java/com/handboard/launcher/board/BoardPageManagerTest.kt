package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test of bolt D31: Home Page Manager.
 * Verifies that BoardPageManager correctly handles adding, removing, reordering, and setting default pages.
 */
class BoardPageManagerTest {

    @Test
    fun initialPagesAreEmpty() {
        val manager = BoardPageManager()
        assertEquals("Initial pages should be empty", 0, manager.pageCount)
    }

    @Test
    fun addPageIncreasesCount() {
        val manager = BoardPageManager()
        manager.addPage()
        assertEquals("Adding a page should increase count", 1, manager.pageCount)
    }

    @Test
    fun removePageDecreasesCount() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        manager.removePage(1)
        assertEquals("Removing a page should decrease count", 1, manager.pageCount)
    }

    @Test
    fun removePageWithUndoRestoresPage() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        manager.removePage(1)
        manager.undoRemove()
        assertEquals("Undoing remove should restore page", 2, manager.pageCount)
    }

    @Test
    fun reorderPageChangesOrder() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        manager.addPage()
        manager.reorderPage(0, 2)
        assertEquals("Reordering page should change order", 2, manager.getPageIndex(0))
    }

    @Test
    fun setDefaultPageUpdatesDefault() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        manager.setDefaultPage(1)
        assertEquals("Setting default page should update default index", 1, manager.defaultPage)
    }

    @Test
    fun defaultPageFollowsReorder() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        manager.setDefaultPage(1)
        manager.reorderPage(1, 0)
        assertEquals("Default page index should follow reorder", 0, manager.defaultPage)
    }

    @Test
    fun getPageIndexReturnsCorrectIndex() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        assertEquals("Page index should be 0", 0, manager.getPageIndex(0))
        assertEquals("Page index should be 1", 1, manager.getPageIndex(1))
    }

    @Test
    fun removePageWithUndoOnlyWorksOnce() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        manager.removePage(1)
        manager.undoRemove()
        manager.undoRemove()
        assertEquals("Undoing remove twice should not restore page", 1, manager.pageCount)
    }

    @Test
    fun reorderPageWithInvalidIndicesDoesNothing() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.addPage()
        manager.reorderPage(0, 5)
        assertEquals("Reordering with invalid index should do nothing", 0, manager.getPageIndex(0))
    }

    @Test
    fun setDefaultPageWithInvalidIndexDoesNothing() {
        val manager = BoardPageManager()
        manager.addPage()
        manager.setDefaultPage(5)
        assertEquals("Setting default page with invalid index should do nothing", 0, manager.defaultPage)
    }
}

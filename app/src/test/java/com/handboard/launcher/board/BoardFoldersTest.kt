package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D1: a folder left with one app goes away and the app takes its place. */
class BoardFoldersTest {

    @Test
    fun aFolderNeedsTwoApps() {
        assertEquals(2, BoardFolders.MIN_APPS)
        assertFalse(BoardFolders.staysFolder(0))
        assertFalse(BoardFolders.staysFolder(1))
        assertTrue(BoardFolders.staysFolder(2))
        assertTrue(BoardFolders.staysFolder(12))
    }

    @Test
    fun theFreedAppTakesTheFoldersPlace() {
        val order = listOf("a:com.one", "f:Games", "a:com.two")
        assertEquals(listOf("a:com.one", "a:com.chess", "a:com.two"), BoardFolders.reorder(order, "Games", "com.chess"))
    }

    @Test
    fun otherTokensAreLeftAlone() {
        val order = listOf("f:Work", "a:com.one", "f:Games")
        assertEquals(listOf("f:Work", "a:com.one", "a:com.chess"), BoardFolders.reorder(order, "Games", "com.chess"))
        assertEquals(order, BoardFolders.reorder(order, "Travel", "com.maps"))
        assertEquals(emptyList<String>(), BoardFolders.reorder(emptyList(), "Games", "com.chess"))
    }

    @Test
    fun aFolderNameIsMatchedExactly() {
        val order = listOf("f:Games 2", "f:Games")
        assertEquals(listOf("f:Games 2", "a:com.chess"), BoardFolders.reorder(order, "Games", "com.chess"))
    }
}

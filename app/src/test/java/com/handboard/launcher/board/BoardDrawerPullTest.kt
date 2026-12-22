package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The drawer under the finger. */
class BoardDrawerPullTest {
    @Test
    fun itGoesWithTheFingerAndStaysInRange() {
        assertEquals(0.3f, BoardDrawerPull.progress(0f, 300f, 1000f), 0.001f)
        assertEquals(0.7f, BoardDrawerPull.progress(1f, -300f, 1000f), 0.001f)
        assertEquals(1f, BoardDrawerPull.progress(0.8f, 500f, 1000f), 0f)
        assertEquals(0f, BoardDrawerPull.progress(0.2f, -500f, 1000f), 0f)
        assertEquals(0.4f, BoardDrawerPull.progress(0.4f, 300f, 0f), 0f)
    }

    @Test
    fun aFlickOrAQuarterOfTheWayDecides() {
        fun open(p: Float, v: Float, was: Boolean) = BoardDrawerPull.settle(p, v, 800f, was)
        assertTrue(open(0.05f, 1500f, false)); assertFalse(open(0.9f, -1500f, true))
        assertTrue(open(0.3f, 0f, false)); assertFalse(open(0.2f, 100f, false))
        assertFalse(open(0.7f, 0f, true)); assertTrue(open(0.8f, -100f, true))
    }

    @Test
    fun theHomeDarkensOnTheWay() {
        assertEquals(listOf(0, 50, 100, 100), listOf(-1f, 0.5f, 1f, 2f).map { BoardDrawerPull.dim(it, 100) })
    }

    @Test
    fun pullingDownClosesOnlyAtTheTopOfTheList() {
        assertTrue(BoardDrawerPull.closes(true, 30f, 5f, 8f))
        assertFalse(BoardDrawerPull.closes(false, 300f, 0f, 8f))
        assertFalse(BoardDrawerPull.closes(true, 4f, 0f, 8f))
        assertFalse(BoardDrawerPull.closes(true, 30f, 60f, 8f))      // sideways: the tabs
    }

    @Test
    fun itSettlesFromWhereItWasLetGoWithoutPassingTheEnd() {
        assertEquals(0.4f, BoardDrawerPull.spring(0.4f, 1f, 2f, 0f), 0.001f)
        val up = (0..40).map { BoardDrawerPull.spring(0.4f, 1f, 9f, it / 60f) }
        assertTrue(up.all { it <= 1f }); assertEquals(1f, up.last(), 0.01f)
        assertEquals(0f, BoardDrawerPull.spring(0.6f, 0f, -3f, 0.6f), 0.01f)
    }
}

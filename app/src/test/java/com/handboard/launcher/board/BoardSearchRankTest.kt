package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Order of search results. */
class BoardSearchRankTest {
    private fun rank(q: String, vararg labels: String) = BoardSearchRank.rank(q, labels.toList()) { it }

    @Test
    fun exactThenPrefixThenWordThenInsideThenTypo() {
        assertEquals(listOf("Clock", "Clocks", "World clock", "Alarmclock", "Clack"), rank("clock", "Clack", "Alarmclock", "World clock", "Clocks", "Clock"))
    }

    @Test
    fun equalResultsKeepTheirOrder() = assertEquals(listOf("Calendar", "Calculator"), rank("cal", "Calendar", "Clock", "Calculator"))

    @Test
    fun oneSlipStillFindsTheApp() {
        assertEquals(listOf("Calendar"), rank("calnedar", "Calendar", "Camera"))
        assertEquals(listOf("Photos"), rank("phtos", "Photos"))
        assertEquals(BoardSearchRank.TYPO, BoardSearchRank.tier("settngs", "Settings"))
    }

    @Test
    fun shortOrDifferentWordsAreNoGuess() {
        assertNull(BoardSearchRank.tier("xy", "Maps"))
        assertNull(BoardSearchRank.tier("weather", "Maps"))
        assertNull(BoardSearchRank.tier("  ", "Maps"))
    }

    @Test
    fun slipsAreCounted() {
        assertEquals(0, BoardSearchRank.slipsBetween("maps", "maps"))
        assertEquals(1, BoardSearchRank.slipsBetween("amps", "maps"))
        assertEquals(1, BoardSearchRank.slipsBetween("map", "maps"))
        assertEquals(2, BoardSearchRank.slipsBetween("mop", "maps"))
    }
}

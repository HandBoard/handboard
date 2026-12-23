package com.handboard.launcher.board

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings, Home icons, Icon gestures. */
class BoardIconSwipeTest {
    @Test
    fun everyChoiceOfBothRowsDoesItsOwnThing() {
        for (key in listOf("swUpIcon", "swDownIcon")) {
            assertEquals(1, BoardSettingsSpec.ROWS.count { it.key == key })
            val row = BoardSettingsSpec.ROWS.first { it.key == key }
            assertEquals(BoardIconSwipe.options(), row.opts)
            val acts = row.opts.map { BoardIconSwipe.parse(it.first) }
            assertEquals(acts.size, acts.toSet().size)
        }
        assertEquals(BoardIconSwipe.Action.SHORTCUTS, BoardIconSwipe.parse("Open app shortcuts"))
        assertEquals(BoardIconSwipe.Action.INFO, BoardIconSwipe.parse("Show app info"))
        assertEquals(BoardIconSwipe.Action.OPEN, BoardIconSwipe.parse("Open an app"))
        assertEquals(BoardIconSwipe.Action.SHORTCUT, BoardIconSwipe.parse("Open a shortcut"))
        assertEquals("set:swUpIcon", BoardIconSwipe.UP_KEY); assertEquals("set:swDownIcon", BoardIconSwipe.DOWN_KEY)
    }

    @Test
    fun theDefaultsAndOldSavedValuesKeepTodaysBehaviour() {
        assertEquals(BoardIconSwipe.Action.NONE, BoardIconSwipe.parse(null))
        assertEquals(BoardIconSwipe.Action.NONE, BoardIconSwipe.parse(""))
        assertEquals(BoardIconSwipe.Action.NONE, BoardIconSwipe.parse("Lock screen"))
        assertFalse(BoardIconSwipe.claims(BoardIconSwipe.parse(null)))
        val down = BoardSettingsSpec.ROWS.first { it.key == "swDownIcon" }
        assertEquals(BoardIconSwipe.Action.NONE, BoardIconSwipe.parse(down.def as String))
        assertEquals(BoardIconSwipe.Action.SHORTCUTS, BoardIconSwipe.parse("  open APP shortcuts "))
        assertEquals(BoardIconSwipe.Action.NONE, BoardIconSwipe.forSwipe(BoardIconSwipe.Action.NONE, BoardIconSwipe.Action.NONE, BoardIconSwipe.UP))
        assertTrue(BoardIconSwipe.claims(BoardIconSwipe.Action.INFO))
    }

    @Test
    fun theTileFollowsTheFingerAndOnlyAFullSwipeFires() {
        val up = BoardIconSwipe.UP; val down = BoardIconSwipe.DOWN
        assertEquals(0, BoardIconSwipe.direction(0f, -5f, 10f)); assertEquals(0, BoardIconSwipe.direction(30f, -40f, 10f))
        assertEquals(up, BoardIconSwipe.direction(3f, -40f, 10f)); assertEquals(down, BoardIconSwipe.direction(-3f, 40f, 10f))
        assertEquals(BoardIconSwipe.Action.INFO, BoardIconSwipe.forSwipe(BoardIconSwipe.Action.INFO, BoardIconSwipe.Action.OPEN, up))
        assertEquals(BoardIconSwipe.Action.OPEN, BoardIconSwipe.forSwipe(BoardIconSwipe.Action.INFO, BoardIconSwipe.Action.OPEN, down))
        assertEquals(BoardIconSwipe.Action.NONE, BoardIconSwipe.forSwipe(BoardIconSwipe.Action.INFO, BoardIconSwipe.Action.OPEN, 0))
        assertEquals(0f, BoardIconSwipe.lift(0f, 30f), 0f); assertEquals(0f, BoardIconSwipe.lift(100f, 0f), 0f)
        val lifts = (-2000..2000 step 50).map { BoardIconSwipe.lift(it.toFloat(), 30f) }
        assertTrue(lifts.all { abs(it) < 30f }); assertTrue(lifts.zipWithNext().all { (a, b) -> a < b })
        assertTrue(BoardIconSwipe.lift(-200f, 30f) < 0f && BoardIconSwipe.lift(200f, 30f) > 0f)
        assertTrue(BoardIconSwipe.fires(-200f, 0f, up, 100f, 1000f)); assertTrue(BoardIconSwipe.fires(-20f, -3000f, up, 100f, 1000f))
        assertFalse(BoardIconSwipe.fires(0f, -3000f, up, 100f, 1000f)); assertFalse(BoardIconSwipe.fires(-20f, -100f, up, 100f, 1000f))
        assertFalse(BoardIconSwipe.fires(200f, 0f, up, 100f, 1000f)); assertFalse(BoardIconSwipe.fires(-200f, 0f, 0, 100f, 1000f))
    }
}

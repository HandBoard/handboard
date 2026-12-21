package com.handboard.launcher.board

import com.handboard.launcher.board.BoardPostureState.PostureType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D8: each posture keeps its own home, saved and migrated without loss. */
class BoardPostureStateTest {

    private val home = BoardPostureState.PostureLayout(
        listOf("a:com.a", "f:Games", "a:com.d"),
        mapOf("Games" to listOf("com.b", "com.c"))
    )
    private val tablet = BoardPostureState.PostureLayout(listOf("a:com.z", "a:com.a"), emptyMap())

    @Test
    fun aNarrowScreenUsesTheSmallScreenPosture() {
        assertEquals(PostureType.COVER, BoardPostureState.postureFor(360, false))
        assertEquals(PostureType.COVER, BoardPostureState.postureFor(599, false))
    }

    @Test
    fun aWideScreenUsesTheTabletPosture() {
        assertEquals(PostureType.TABLET, BoardPostureState.postureFor(600, false))
        assertEquals(PostureType.TABLET, BoardPostureState.postureFor(840, false))
    }

    @Test
    fun anOpenFoldIsTheInnerPostureWhateverTheWidth() {
        assertEquals(PostureType.INNER, BoardPostureState.postureFor(360, true))
        assertEquals(PostureType.INNER, BoardPostureState.postureFor(700, true))
    }

    @Test
    fun eachPostureHasItsOwnSetKey() {
        assertEquals("set:layout_cover", BoardPostureState.keyFor(PostureType.COVER))
        assertEquals("set:layout_inner", BoardPostureState.keyFor(PostureType.INNER))
        assertEquals("set:layout_tablet", BoardPostureState.keyFor(PostureType.TABLET))
        val keys = PostureType.values().map { BoardPostureState.keyFor(it) }.toSet()
        assertEquals(PostureType.values().size, keys.size)
    }

    @Test
    fun everyPostureHasASpokenName() {
        for (posture in PostureType.values()) {
            assertTrue(BoardPostureState.label(posture).isNotEmpty())
        }
    }

    @Test
    fun theLastPostureIsReadBackAndUnknownValuesAreIgnored() {
        assertEquals(PostureType.TABLET, BoardPostureState.parsePosture("TABLET"))
        assertNull(BoardPostureState.parsePosture(null))
        assertNull(BoardPostureState.parsePosture("ANY"))
    }

    @Test
    fun aSavedLayoutReadsBackTheSame() {
        assertEquals(home, BoardPostureState.decode(BoardPostureState.encode(home)))
        assertEquals(tablet, BoardPostureState.decode(BoardPostureState.encode(tablet)))
    }

    @Test
    fun aMissingOrEmptyLayoutReadsAsNotSaved() {
        assertNull(BoardPostureState.decode(null))
        assertNull(BoardPostureState.decode(""))
    }

    @Test
    fun tabsAndLinesInNamesDoNotBreakTheSavedForm() {
        val dirty = BoardPostureState.PostureLayout(listOf("f:A\tB"), mapOf("A\tB" to listOf("com.x")))
        val expected = BoardPostureState.PostureLayout(listOf("f:A B"), mapOf("A B" to listOf("com.x")))
        assertEquals(expected, BoardPostureState.decode(BoardPostureState.encode(dirty)))
    }

    @Test
    fun aSingleOldLayoutIsCopiedToEveryPostureOnFirstRun() {
        val text = BoardPostureState.encode(home)
        val writes = BoardPostureState.migrationWrites(emptyMap(), home)
        for (posture in PostureType.values()) {
            assertEquals(text, writes[BoardPostureState.keyFor(posture)])
        }
        assertEquals(home, BoardPostureState.decode(writes[BoardPostureState.keyFor(PostureType.TABLET)]))
    }

    @Test
    fun aSavedPostureLayoutIsNeverOverwrittenByMigration() {
        val saved = mapOf(BoardPostureState.keyFor(PostureType.TABLET) to BoardPostureState.encode(tablet))
        val writes = BoardPostureState.migrationWrites(saved, home)
        assertFalse(writes.containsKey(BoardPostureState.keyFor(PostureType.TABLET)))
        assertTrue(writes.containsKey(BoardPostureState.keyFor(PostureType.COVER)))
    }

    @Test
    fun leavingAPostureSavesItsHomeAndArrivingLoadsTheSavedOne() {
        val saved = mapOf(BoardPostureState.keyFor(PostureType.TABLET) to BoardPostureState.encode(tablet))
        val result = BoardPostureState.switchTo(saved, PostureType.COVER, PostureType.TABLET, home)
        assertEquals(BoardPostureState.encode(home), result.writes[BoardPostureState.keyFor(PostureType.COVER)])
        assertFalse(result.writes.containsKey(BoardPostureState.keyFor(PostureType.TABLET)))
        assertEquals(tablet, result.live)
    }

    @Test
    fun arrivingAtAPostureWithNoSavedHomeCopiesTheCurrentOne() {
        val result = BoardPostureState.switchTo(emptyMap(), PostureType.COVER, PostureType.TABLET, home)
        assertEquals(home, result.live)
        assertEquals(BoardPostureState.encode(home), result.writes[BoardPostureState.keyFor(PostureType.TABLET)])
    }

    @Test
    fun aSwitchToTheSamePostureChangesNothing() {
        val result = BoardPostureState.switchTo(emptyMap(), PostureType.TABLET, PostureType.TABLET, home)
        assertTrue(result.writes.isEmpty())
        assertEquals(home, result.live)
    }
}

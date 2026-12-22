package com.handboard.launcher.board

import com.handboard.launcher.board.BoardGestureActions.Action
import com.handboard.launcher.board.BoardGestureActions.Gesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The choices for the home gestures. */
class BoardGestureActionsTest {
    @Test
    fun everyChoiceWorksForEveryGesture() {
        for (g in Gesture.values()) for ((value, _) in BoardGestureActions.OPTIONS) assertEquals(value, BoardGestureActions.parse(value, g).label)
    }

    @Test
    fun withoutAChoiceNothingChanges() {
        assertEquals(Action.DRAWER, BoardGestureActions.parse(null, Gesture.SWIPE_UP))
        assertEquals(Action.NOTIFICATIONS, BoardGestureActions.parse("", Gesture.SWIPE_DOWN))
        assertEquals(Action.NONE, BoardGestureActions.parse(null, Gesture.DOUBLE_TAP))
    }

    @Test
    fun aChoiceThatIsGoneDoesNothing() = assertEquals(Action.NONE, BoardGestureActions.parse("Lock screen", Gesture.SWIPE_UP))

    @Test
    fun theSettingsRowsUseTheseGesturesAndChoices() {
        for (g in Gesture.values()) {
            val row = BoardSettingsSpec.ROWS.single { it.key == g.key }
            assertEquals(g.fallback, row.def)
            assertEquals(BoardGestureActions.OPTIONS, row.opts)
        }
        assertEquals(BoardGestureActions.OPTIONS.size, BoardGestureActions.OPTIONS.map { it.first }.toSet().size)
    }

    @Test
    fun twoFingersPinchOrSwipe() {
        assertEquals(Gesture.PINCH_IN, BoardGestureActions.twoFinger(600f, 300f, 0f, 100f))
        assertEquals(Gesture.PINCH_OUT, BoardGestureActions.twoFinger(200f, 400f, 0f, 100f))
        assertEquals(Gesture.TWO_UP, BoardGestureActions.twoFinger(300f, 310f, -200f, 100f))
        assertEquals(Gesture.TWO_DOWN, BoardGestureActions.twoFinger(300f, 290f, 200f, 100f))
        assertNull(BoardGestureActions.twoFinger(300f, 310f, 20f, 100f))
    }

    @Test
    fun aDoubleTapIsQuickAndInOnePlace() {
        assertTrue(BoardGestureActions.isDoubleTap(1000, 1200, 5f, 50f))
        assertFalse(BoardGestureActions.isDoubleTap(1000, 1600, 5f, 50f))
        assertFalse(BoardGestureActions.isDoubleTap(1000, 1200, 90f, 50f))
        assertFalse(BoardGestureActions.isDoubleTap(0, 100, 0f, 50f))
    }
}

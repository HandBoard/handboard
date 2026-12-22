package com.handboard.launcher.board

import kotlin.math.abs

/** What each home gesture does (Settings, Gestures and inputs). Pure rules, no Android imports. */
object BoardGestureActions {
    /** A gesture and the settings key of its choice; [fallback] is what it does until something else is chosen. */
    enum class Gesture(val key: String, val fallback: String) {
        SWIPE_UP("gSwUp", "Open app drawer"), SWIPE_DOWN("gSwDown", "Show notifications"),
        TWO_UP("gSw2Up", "None"), TWO_DOWN("gSw2Down", "None"),
        PINCH_IN("gPinchIn", "Edit home screen"), PINCH_OUT("gPinchOut", "None"), DOUBLE_TAP("gDouble", "None");

        val prefKey get() = "set:$key"
        val appKey get() = "set:${key}App"
        val appNameKey get() = "set:${key}AppName"
    }

    enum class Action(val label: String) {
        NONE("None"), DRAWER("Open app drawer"), SEARCH("Search"), NOTIFICATIONS("Show notifications"), QUICK_SETTINGS("Quick settings"),
        PAGES("Home pages"), EDIT("Edit home screen"), SETTINGS("Board settings"), NIGHT("Toggle night mode"),
        NEXT_PAGE("Next page"), PREVIOUS_PAGE("Previous page"), VOICE("Voice search"), OPEN_APP("Open an app")
    }

    const val OPEN_APP = "Open an app"

    /** The choices of every gesture row: only what really works, each once. */
    val OPTIONS: List<Pair<String, String>> = Action.values().map { it.label to it.label }

    /** The action of a saved choice. Nothing saved gives the gesture's own default; a choice that no longer exists does nothing. */
    fun parse(saved: String?, g: Gesture): Action {
        val want = if (saved.isNullOrBlank()) g.fallback else saved.trim()
        return Action.values().firstOrNull { it.label == want } ?: Action.NONE
    }

    fun byKey(key: String?): Gesture? = Gesture.values().firstOrNull { it.key == key }

    /** Two fingers: a clear change of distance is a pinch, else a long enough way up or down is a swipe. */
    fun twoFinger(startSpan: Float, endSpan: Float, dy: Float, minWay: Float): Gesture? = when {
        startSpan > 0 && endSpan < startSpan * 0.72f -> Gesture.PINCH_IN
        startSpan > 0 && endSpan > startSpan * 1.4f -> Gesture.PINCH_OUT
        abs(dy) < minWay -> null
        dy < 0 -> Gesture.TWO_UP
        else -> Gesture.TWO_DOWN
    }

    /** True when a tap on free space at [now] makes a double tap with the one at [last]. */
    fun isDoubleTap(last: Long, now: Long, distance: Float, reach: Float): Boolean = last > 0 && now - last in 30..380 && distance <= reach
}

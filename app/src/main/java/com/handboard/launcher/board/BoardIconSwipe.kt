package com.handboard.launcher.board

import kotlin.math.abs

/** Settings, Home icons, Icon gestures. */
object BoardIconSwipe {
    enum class Action(val label: String) { NONE("None"), SHORTCUTS("Open app shortcuts"), INFO("Show app info"), OPEN("Open an app"), SHORTCUT("Open a shortcut") }
    const val UP_KEY = "set:swUpIcon"
    const val DOWN_KEY = "set:swDownIcon"
    const val UP = -1
    const val DOWN = 1
    const val LIFT_DP = 12f
    const val WAY_DP = 48f

    /** Parse a saved label to an action; null or unknown gives NONE. */
    fun parse(saved: String?): Action {
        val s = saved?.trim()?.lowercase() ?: return Action.NONE
        return Action.values().find { it.label.lowercase() == s } ?: Action.NONE
    }

    /** Returns the list of choices for Settings rows. */
    fun options(): List<Pair<String, String>> = Action.values().map { it.label to it.label }

    /** True when the action actually does something on a swipe. */
    fun claims(action: Action): Boolean = action != Action.NONE

    /** Which way the finger moved; 0 means not enough or diagonal. */
    fun direction(dx: Float, dy: Float, slop: Float): Int {
        if (abs(dy) <= slop || abs(dy) <= 2 * abs(dx)) return 0
        return if (dy < 0) UP else DOWN
    }

    /** Picks the up or down action based on the detected direction. */
    fun forSwipe(up: Action, down: Action, direction: Int): Action =
        when (direction) {
            UP -> up
            DOWN -> down
            else -> Action.NONE
        }

    /** Rubber-bands the finger lift so it never exceeds maxPx. */
    fun lift(dy: Float, maxPx: Float): Float {
        if (maxPx <= 0f) return 0f
        return dy * maxPx / (abs(dy) + maxPx)
    }

    /** True when the swipe travelled far enough or flicked fast enough. */
    fun fires(dy: Float, speedY: Float, direction: Int, way: Float, flick: Float): Boolean {
        if (direction == 0) return false
        val travel = dy * direction
        val v = speedY * direction
        return travel >= way || (travel > 0 && v >= flick)
    }
}

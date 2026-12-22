package com.handboard.launcher.board

import kotlin.math.abs

/** The app drawer under the finger: 0 is out of sight below the screen, 1 is open. Pure rules, no Android imports. */
object BoardDrawerPull {
    /** Where the drawer is when the finger has gone [up] px (down is negative) and the whole way is [way] px. */
    fun progress(from: Float, up: Float, way: Float): Float = if (way <= 0f) from.coerceIn(0f, 1f) else (from + up / way).coerceIn(0f, 1f)

    /**
     * Open or closed when the finger lifts. A flick of at least [flick] px per second decides by its direction; otherwise a short
     * way is enough: about a thumb's width up opens it, a quarter of the way down closes it.
     */
    fun settle(progress: Float, upSpeed: Float, flick: Float, wasOpen: Boolean): Boolean = when {
        abs(upSpeed) >= flick -> upSpeed > 0
        wasOpen -> progress > 0.75f
        else -> progress >= 0.1f
    }

    /** The darkness behind the drawer, up to [full]. */
    fun dim(progress: Float, full: Int): Int = Math.round(progress.coerceIn(0f, 1f) * full)

    /** Pulling down closes the drawer when the list is at its top; sideways movement belongs to the tabs. */
    fun closes(listAtTop: Boolean, down: Float, side: Float, slop: Float): Boolean = listAtTop && down > slop && down > abs(side)

    /** Where the drawer is [t] seconds after it was let go at [from] with [speed] (ways per second). It never leaves 0..1. */
    fun spring(from: Float, to: Float, speed: Float, t: Float): Float = (to + BoardPaging.spring(from - to, speed, t)).coerceIn(0f, 1f)
}

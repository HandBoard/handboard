package com.handboard.launcher.board

import kotlin.math.abs
import kotlin.math.exp

/** How the home pages move under the finger and settle. Pure rules, no Android imports. All ways in px, speeds in px per second. */
object BoardPaging {
    /** How far the page is drawn from its place when the finger has gone [way]. Past the first and the last page it moves a third of that. */
    fun offset(way: Float, width: Float, first: Boolean, last: Boolean): Float {
        val w = way.coerceIn(-width, width)
        return if (w > 0 && first || w < 0 && last) w / 3f else w
    }

    /** The page change when the finger lifts: -1, 0 or 1. A quick flick counts even when it is short; a slow move counts from a third of the page. */
    fun settle(offset: Float, speed: Float, width: Float, first: Boolean, last: Boolean, flick: Float): Int {
        val by = when {
            abs(speed) > flick && speed * offset >= 0 -> if (speed < 0) 1 else -1
            abs(speed) > flick -> 0                                                       // thrown back towards where it came from
            offset < -width / 3f -> 1
            offset > width / 3f -> -1
            else -> 0
        }
        return if (by < 0 && first || by > 0 && last) 0 else by
    }

    /** A spring without overshoot: where the page is [t] seconds after it was let go at [from] with [speed]. */
    fun spring(from: Float, speed: Float, t: Float): Float = (from + (speed + STIFF * from) * t) * exp(-STIFF * t)

    /** How fast the spring settles. */
    const val STIFF = 17f
}

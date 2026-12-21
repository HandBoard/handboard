package com.handboard.launcher.board

import android.graphics.Color

/**
 * Central Board colour tokens — a thin facade over the active theme (BoardThemes.active) with a
 * day/night swap. Chrome, labels and the wallpaper read these; app tile art uses the fixed
 * classic-16 palette and does not change with the theme/night.
 */
object BoardTheme {
    var night = false

    private val t get() = BoardThemes.active
    private fun p(a: IntArray) = if (night) a[1] else a[0]

    val paper get() = p(t.paper)
    val case get() = p(t.case)
    val ink get() = p(t.ink)
    val hi get() = p(t.hi)
    val lo get() = p(t.lo)
    val halo get() = p(t.halo)
    val rubric get() = p(t.rubric)
    val field get() = p(t.field)
    val scrim get() = p(t.scrim)
    val line = Color.BLACK

    val railFill get() = t.railFill
    val railHi get() = t.railHi
    val railLo get() = t.railLo
    val railInk get() = t.railInk

    val undoToastFill get() = t.undoToastFill
    val undoToastInk get() = t.undoToastInk

    // wallpaper: three dither tones, dark(top) -> base(mid) -> light(bottom), each [r,g,b]
    val wallDark get() = if (night) t.wallNight[0] else t.wallDay[0]
    val wallBase get() = if (night) t.wallNight[1] else t.wallDay[1]
    val wallLight get() = if (night) t.wallNight[2] else t.wallDay[2]
}

package com.handboard.launcher.board

import kotlin.math.exp

/** Where a dragged tile would land and how the others make room. Pure rules, no Android imports. A leaf is 4 columns wide. */
object BoardDragRules {
    const val COLS = 4
    /** The finger rests this long beside a tile before the others move aside, so a tile can still be reached to make a folder. */
    const val WAIT_MS = 170L
    /** At the edge of the screen the page turns after this time. */
    const val EDGE_MS = 550L

    /** What is under the finger: over the middle of tile [onto] (-1: none), or the place [insert] in the leaf (-1: stay as it is). */
    data class Aim(val onto: Int, val insert: Int)

    /** The place on the grid where tile [index] is shown while there is a gap at [gap] (-1: no gap). */
    fun slot(index: Int, gap: Int): Int = if (gap in 0..index) index + 1 else index

    /**
     * [x], [y] are measured from the first tile of the leaf in the unit of the pitches; a tile fills [tileX] by [tileY] of its cell.
     * [count] tiles are in the leaf without the dragged one, and the gap is at [gap] now.
     */
    fun aim(x: Float, y: Float, pitchX: Float, pitch: Float, tileX: Float, tileY: Float, count: Int, gap: Int): Aim {
        val col = Math.floor((x / pitchX).toDouble()).toInt().coerceIn(0, COLS - 1); val row = Math.floor((y / pitch).toDouble()).toInt().coerceAtLeast(0)
        val at = row * COLS + col
        if (at == gap) return Aim(-1, gap)
        val index = if (gap in 0 until at) at - 1 else at
        if (index >= count) return Aim(-1, count)
        val fx = (x - col * pitchX) / tileX; val fy = (y - row * pitch) / tileY
        if (fx in 0.2f..0.8f && fy in 0.12f..0.92f) return Aim(index, -1)
        return Aim(-1, if (fx < 0.5f) index else index + 1)
    }

    /** One step of an even glide from [from] to [to] after [dt] seconds. */
    fun glide(from: Float, to: Float, dt: Float): Float = to + (from - to) * exp(-GLIDE * dt)
    private const val GLIDE = 19f
}

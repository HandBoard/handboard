package com.handboard.launcher.board

import kotlin.math.exp

/** Where a dragged tile would land and how the others make room. Pure rules, no Android imports. */
object BoardDragRules {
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
    fun aim(x: Float, y: Float, pitchX: Float, pitch: Float, tileX: Float, tileY: Float, count: Int, gap: Int, cols: Int = BoardGridSize.COLS): Aim =
        aim(x, y, pitchX, pitch, tileX, tileY, BoardFlow.place(List(if (gap in 0..count) count + 1 else count) { BoardFlow.ONE }, cols, Int.MAX_VALUE / cols), gap, cols) { true }

    /** The same with widgets: [spots] are the places of all tiles now, the gap among them. [folder] tells whether tile n can take the dragged one. */
    fun aim(x: Float, y: Float, pitchX: Float, pitch: Float, tileX: Float, tileY: Float, spots: List<BoardFlow.Spot>, gap: Int, cols: Int, folder: (Int) -> Boolean): Aim {
        val col = Math.floor((x / pitchX).toDouble()).toInt().coerceIn(0, cols - 1); val row = Math.floor((y / pitch).toDouble()).toInt().coerceAtLeast(0)
        val at = spots.indexOfFirst { it.covers(col, row) }
        val open = gap in spots.indices
        if (at < 0) return Aim(-1, if (open) spots.size - 1 else spots.size)
        if (open && at == gap) return Aim(-1, gap)
        val index = if (open && at > gap) at - 1 else at; val s = spots[at]
        val fx = (x - s.col * pitchX) / (tileX + (s.w - 1) * pitchX); val fy = (y - s.row * pitch) / (tileY + (s.h - 1) * pitch)
        if (fx in 0.2f..0.8f && fy in 0.12f..0.92f && folder(index)) return Aim(index, -1)
        return Aim(-1, if (fx < 0.5f) index else index + 1)
    }

    /** One step of an even glide from [from] to [to] after [dt] seconds. */
    fun glide(from: Float, to: Float, dt: Float): Float = to + (from - to) * exp(-GLIDE * dt)
    private const val GLIDE = 19f
}

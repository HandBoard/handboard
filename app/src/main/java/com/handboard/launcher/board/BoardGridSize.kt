package com.handboard.launcher.board

import kotlin.math.min

/**
 * The home with another number of rows and columns (Settings, Home screen, Desktop grid). BoardEngine lays out 4 columns and 5 rows;
 * any other size is fitted into the same space here: tiles keep their size as long as they fit, then they get smaller. Pure rules, in dp.
 */
object BoardGridSize {
    const val ROWS = 5
    const val COLS = 4
    val ROW_RANGE = 3..7
    val COL_RANGE = 3..6

    fun rows(saved: Int) = saved.coerceIn(ROW_RANGE)
    fun cols(saved: Int) = saved.coerceIn(COL_RANGE)

    /** Tiles on one leaf. */
    fun capacity(rows: Int, cols: Int) = rows(rows) * cols(cols)

    fun fit(a: BoardEngine.Layout, rowsWanted: Int, colsWanted: Int): BoardEngine.Layout {
        val rows = rows(rowsWanted); val cols = cols(colsWanted)
        val spills = a.m < 0                                                  // small screens with a side rail: four full tiles are wider than the leaf
        if (rows == ROWS && cols == COLS && !spills) return a
        // across: the leaf keeps its width; the tiles share it
        val pitchX = if (cols == COLS && !spills) a.pitchX else min((a.L - 2 * (if (a.L < 300) SIDE / 3 else SIDE)) / cols, a.pitchX * 5 / 4)
        val wide = min(a.t, pitchX - GAP_X)
        // down: from the top of the first row to the dock (or to the widgets below the page)
        val room = a.above + a.leafH + a.belowPage.toInt() - 2 * EDGE
        var label = a.label
        var pitch = min(a.pitch, (room + a.rg) / rows)
        if (label > 0 && pitch - label - GAP_Y < MIN_TILE) label = 0          // very low screens: names go before tiles get too small
        pitch = min(pitch, (room + GAP_Y) / rows)
        val high = min(a.th, pitch - label - GAP_Y)
        // the tile keeps its shape
        val scale = min(wide / a.t.toDouble(), high / a.th.toDouble())
        val t = (a.t * scale).toInt(); val th = (a.th * scale).toInt()
        val leafH = rows * pitch - (pitch - th - label)
        val m = (a.L - (cols - 1) * pitchX - t) / 2.0
        // the first row stays where it is when the rows fit below it, so the home does not jump while the number is changed
        val free = a.above + a.leafH + a.belowPage.toInt() - leafH
        val above = min(maxOf(0, a.above), free / 2)
        return a.copy(t = t, th = th, label = label, m = m, g = pitchX - t, rg = pitch - th - label, pitchX = pitchX, pitch = pitch, leafH = leafH,
            top = a.top - a.above + above, above = above, belowPage = (free - above).toDouble())
    }

    private const val SIDE = 12
    private const val EDGE = 4
    private const val GAP_X = 8
    private const val GAP_Y = 6
    private const val MIN_TILE = 40
}

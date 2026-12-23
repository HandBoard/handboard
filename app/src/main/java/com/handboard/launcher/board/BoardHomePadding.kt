package com.handboard.launcher.board

import kotlin.math.max
import kotlin.math.min

/** The room around the icons of a home page and the way the screen is held (Settings, Home screen, Layout). Pure rules, in dp. */
object BoardHomePadding {
    /** How much is taken away from today's margin (below 0) or added to it. Medium is today's page. */
    enum class Pad(val label: String) { NONE("None"), SMALL("Small"), MEDIUM("Medium"), LARGE("Large"), EXTRA("Extra large") }

    fun pad(saved: String?): Pad = Pad.values().firstOrNull { it.label == saved } ?: Pad.MEDIUM

    /** The new margin when today's is [now] and the least one is [least]. */
    private fun margin(now: Double, least: Double, p: Pad): Double = when (p) {
        Pad.NONE -> min(now, least)
        Pad.SMALL -> min(now, (now + least) / 2)
        Pad.MEDIUM -> now
        Pad.LARGE -> now + STEP
        Pad.EXTRA -> now + 2 * STEP
    }

    fun fit(a: BoardEngine.Layout, cols: Int, rows: Int, across: Pad, down: Pad): BoardEngine.Layout {
        var b = a
        if (across != Pad.MEDIUM && cols > 1) {
            // the icons move together or apart; they get smaller only when they would touch
            val smallest = min(a.t, MIN_TILE)
            val m = min(margin(a.m, 4.0, across), max(a.m, (a.L - cols * smallest - (cols - 1) * GAP_X) / 2.0))
            val t = min(a.t, ((a.L - 2 * m - (cols - 1) * GAP_X) / cols).toInt()); val pitch = ((a.L - 2 * m - t) / (cols - 1)).toInt()
            val th = if (t == a.t) a.th else a.th * t / a.t
            b = b.copy(t = t, th = th, pitchX = pitch, g = pitch - t, m = (a.L - (cols - 1) * pitch - t) / 2.0, rg = a.pitch - th - a.label, leafH = (rows - 1) * a.pitch + th + a.label)
        }
        if (down != Pad.MEDIUM && rows > 1) {
            val cell = b.th + b.label; val room = b.above + b.leafH + b.belowPage.toInt()
            val top = margin(b.above.toDouble(), 2.0, down).toInt()
            val most = (room - 2 * 2 - cell) / (rows - 1)
            val want = when (down) {
                Pad.NONE -> min(most, b.pitch * 5 / 4)                     // the rows spread over the page
                Pad.SMALL -> min(most, b.pitch * 9 / 8)
                else -> max(cell + GAP_Y, b.pitch - 2 * (top - b.above) / (rows - 1))
            }
            val pitch = max(min(b.pitch, want), if (want > b.pitch) want else cell + GAP_Y)
            val leafH = (rows - 1) * pitch + cell; val above = min(max(0, top), max(0, room - leafH))
            b = b.copy(pitch = pitch, rg = pitch - cell, leafH = leafH, top = b.top - b.above + above, above = above, belowPage = (room - leafH - above).toDouble())
        }
        return b
    }

    /** The value Android wants for a choice: portrait 1, landscape 0, and -1 leaves it to the system. */
    fun orientation(saved: String?): Int = when (saved) { "Portrait" -> 1; "Landscape" -> 0; else -> -1 }

    private const val STEP = 10.0
    private const val MIN_TILE = 40
    private const val GAP_X = 6
    private const val GAP_Y = 4
}

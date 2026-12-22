package com.handboard.launcher.board

/** How big an icon may really be drawn. Pure rule, no Android imports. */
object BoardLiveSize {
    /**
     * The scale for a tile of [t] x [th] when [wanted] is chosen: at most what fits between its neighbours ([pitchX] apart) and above the row
     * below ([pitch] apart), with [below] left free for its name. Growing happens to both sides, so half of the extra height is below.
     */
    fun scale(wanted: Float, t: Float, th: Float, pitchX: Float, pitch: Float, below: Float): Float {
        if (wanted <= 1f || t <= 0f || th <= 0f) return wanted
        val wide = (pitchX - 4f) / t
        val high = 1f + 2f * (pitch - th - below) / th / 2f
        return minOf(wanted, maxOf(1f, wide), maxOf(1f, high))
    }
}

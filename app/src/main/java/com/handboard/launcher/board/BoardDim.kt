package com.handboard.launcher.board

    /** Maximum percentage value for the dim slider. */
    object BoardDim {
        const val MAX_PERCENT = 100
        const val day = 50

    /** Calculates the alpha (0–255) of the black overlay based on the switch state and percentage. */
    fun alpha(on: Boolean, percent: Int): Int {
        if (!on) return 0
        val clamped = percent.coerceIn(0, MAX_PERCENT)
        return clamped * 255 / MAX_PERCENT
    }
}

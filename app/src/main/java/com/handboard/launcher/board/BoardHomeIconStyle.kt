package com.handboard.launcher.board

import kotlin.math.PI
import kotlin.math.sin

/** Choices of Settings, Home icons: the letters of the names, the menu of a held icon and the movement in edit mode. Pure rules. */
object BoardHomeIconStyle {
    /** The system font family of a choice; null for the pixel font of the theme. */
    fun family(saved: String?): String? = when (saved) {
        "System" -> "sans-serif"
        "Condensed" -> "sans-serif-condensed"
        "Medium" -> "sans-serif-medium"
        "Light" -> "sans-serif-light"
        "Black" -> "sans-serif-black"
        else -> null
    }

    /** What the menu of a held icon shows. */
    data class Menu(val shortcuts: Int = 4, val select: Boolean = true, val info: Boolean = true)
    fun menu(shortcuts: Boolean, most: Int, select: Boolean, info: Boolean) = Menu(if (shortcuts) most.coerceIn(1, 5) else 0, select, info)

    /** How far a tile is turned in edit mode, in degrees. Neighbours are out of step, so the page never swings as one. */
    fun jiggle(token: String, ms: Long): Float {
        val n = token.hashCode() and 0xff
        val turn = 260.0 + n % 7 * 14
        return (TILT * sin(2 * PI * ((ms % 100_000L) / turn + n / 256.0))).toFloat()
    }
    const val TILT = 1.7
}

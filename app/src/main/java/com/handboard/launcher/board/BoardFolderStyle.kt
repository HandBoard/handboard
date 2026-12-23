package com.handboard.launcher.board

import kotlin.math.max
import kotlin.math.min

/** Settings, Folders: how a folder looks on the home and what its window shows. Pure rules, no Android imports. */
object BoardFolderStyle {
    /** One small icon on a folder tile: its corner and size in parts of the tile, turned by [turn] degrees. */
    data class Mini(val x: Float, val y: Float, val size: Float, val turn: Float = 0f)

    val PREVIEWS = listOf("Grid", "Line", "Stack", "Fan")
    const val FULL_SCALE = 80            // "Preview icon size" that gives the usual look

    /** The small icons for [count] apps, first one first; draw them in reverse, so the first app lies on top. [scale] is the setting in percent. */
    fun minis(style: String?, count: Int, scale: Int): List<Mini> {
        val k = scale.coerceIn(50, 100) / FULL_SCALE.toFloat()
        fun at(cx: Float, cy: Float, s: Float, turn: Float = 0f) = (s * k).let { Mini(cx - it / 2, cy - it / 2, it, turn) }
        return when (style) {
            "Line" -> { val n = min(count, 3); val s = 0.24f; val gap = 0.03f; val left = 0.5f - (n * s + (n - 1) * gap) / 2; (0 until n).map { at(left + it * (s + gap) + s / 2, 0.5f, s) } }
            "Stack" -> { val n = min(count, 3); val mid = (n - 1) / 2f; (0 until n).map { at(0.5f + (mid - it) * 0.12f, 0.5f + (mid - it) * 0.12f, 0.44f) } }
            "Fan" -> { val n = min(count, 3); val mid = (n - 1) / 2f; (0 until n).map { at(0.5f + (it - mid) * 0.2f, 0.5f + kotlin.math.abs(it - mid) * 0.05f, 0.38f, (it - mid) * 14f) } }
            else -> {
                val n = min(count, 4); val gap = 0.056f; val s = 0.322f; val rows = (n + 1) / 2
                (0 until n).map { i ->
                    val r = i / 2; val inRow = if (r == rows - 1) n - r * 2 else 2
                    at(0.5f + (i % 2 - (inRow - 1) / 2f) * (s + gap), 0.5f + (r - (rows - 1) / 2f) * (s + gap), s)
                }
            }
        }
    }

    /** The shape of the tile behind the small icons; null draws none. */
    fun shape(saved: String?): BoardIconShape.Shape? = when (saved) {
        "None" -> null
        "Circle" -> BoardIconShape.Shape.CIRCLE
        "Squircle" -> BoardIconShape.Shape.SQUIRCLE
        else -> BoardIconShape.Shape.THEME
    }
    fun alpha(transparency: Int): Int = 255 * (100 - transparency.coerceIn(0, 100)) / 100

    /** What the open folder shows. */
    data class Window(val columns: Int = 4, val iconScale: Float = 1f, val labels: Boolean = true, val labelScale: Float = 1f, val closes: Boolean = true)
    fun window(columns: Int, iconSize: Int, labels: Boolean, labelSize: String?, closes: Boolean) =
        Window(columns.coerceIn(2, 6), iconSize.coerceIn(50, 150) / 100f, labels, when (labelSize) { "Small" -> 0.85f; "Large" -> 1.25f; else -> 1f }, closes)

    /** Columns of the window: not more than there are apps or than fit, and never one alone. */
    fun columns(apps: Int, wanted: Int, fit: Int): Int = max(2, min(min(apps, wanted), max(2, fit)))
}

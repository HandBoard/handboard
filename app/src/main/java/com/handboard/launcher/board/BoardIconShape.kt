package com.handboard.launcher.board

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.PI
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** Pure mask outlines, normalised areas, and parse/options for the icon shape choice. */
object BoardIconShape {
    /** The five selectable shapes and their persisted ids / display labels. */
    enum class Shape(val id: String, val label: String) {
        THEME("theme", "Theme's own"),
        SQUARE("square", "Square"),
        ROUNDED("rounded", "Rounded"),
        SQUIRCLE("squircle", "Squircle"),
        CIRCLE("circle", "Circle")
    }

    /** SharedPreferences key for the user's icon shape choice. */
    const val KEY = "set:icShape"

    /** Every shape covers this part of the tile, so no icon looks bigger than another: a circle as wide as the tile. */
    const val TARGET_AREA = PI / 4

    /** Parses a saved string into a shape; null or unknown yields THEME. */
    fun parse(saved: String?): Shape {
        if (saved == null) return Shape.THEME
        val s = saved.trim().lowercase()
        for (shape in Shape.values()) {
            if (shape.id == s || shape.label.lowercase() == s) return shape
        }
        return Shape.THEME
    }

    /** True when the parsed shape is THEME, meaning the current look draws. */
    fun drawsCurrent(saved: String?): Boolean = parse(saved) == Shape.THEME

    /** Returns (id, label) for every shape in declared order. */
    fun options(): List<Pair<String, String>> = Shape.values().map { it.id to it.label }

    /** Returns the unit-square outline points for a shape; empty array for THEME. */
    fun outline(shape: Shape): DoubleArray {
        return when (shape) {
            Shape.THEME -> doubleArrayOf()
            Shape.SQUARE -> normalize(doubleArrayOf(0.0, 0.0, 1.0, 0.0, 1.0, 1.0, 0.0, 1.0))
            Shape.CIRCLE -> {
                val pts = DoubleArray(64 * 2)
                for (i in 0 until 64) {
                    val t = i * 2 * PI / 64
                    pts[i * 2] = 0.5 + 0.5 * cos(t)
                    pts[i * 2 + 1] = 0.5 + 0.5 * sin(t)
                }
                normalize(pts)
            }
            Shape.SQUIRCLE -> {
                val pts = DoubleArray(64 * 2)
                for (i in 0 until 64) {
                    val t = i * 2 * PI / 64
                    val cx = cos(t)
                    val cy = sin(t)
                    pts[i * 2] = 0.5 + 0.5 * sign(cx) * abs(cx).pow(0.5)
                    pts[i * 2 + 1] = 0.5 + 0.5 * sign(cy) * abs(cy).pow(0.5)
                }
                normalize(pts)
            }
            Shape.ROUNDED -> {
                val r = 0.16
                val pts = mutableListOf<Double>()
                fun addArc(cx: Double, cy: Double, startAngle: Double, endAngle: Double) {
                    for (i in 0..8) {
                        val a = startAngle + i * (endAngle - startAngle) / 8.0
                        pts.add(cx + r * cos(a))
                        pts.add(cy + r * sin(a))
                    }
                }
                addArc(r, r, PI, 1.5 * PI)
                pts.add(1.0 - r); pts.add(0.0)
                addArc(1.0 - r, r, 1.5 * PI, 2.0 * PI)
                pts.add(1.0); pts.add(1.0 - r)
                addArc(1.0 - r, 1.0 - r, 0.0, 0.5 * PI)
                pts.add(r); pts.add(1.0)
                addArc(r, 1.0 - r, 0.5 * PI, PI)
                pts.add(0.0); pts.add(r)
                normalize(pts.toDoubleArray())
            }
        }
    }

    /** Normalises an outline to TARGET_AREA by scaling about (0.5, 0.5). */
    private fun normalize(pts: DoubleArray): DoubleArray {
        val rawArea = area(pts)
        val k = sqrt(TARGET_AREA / rawArea)
        val cx = 0.5
        val cy = 0.5
        val res = DoubleArray(pts.size)
        for (i in pts.indices step 2) {
            res[i] = (cx + (pts[i] - cx) * k).coerceIn(0.0, 1.0)
            res[i + 1] = (cy + (pts[i + 1] - cy) * k).coerceIn(0.0, 1.0)
        }
        return res
    }

    /** Shoelace area of unit-square points; absolute value, halved. */
    fun area(points: DoubleArray): Double {
        var sum = 0.0
        for (i in points.indices step 2) {
            val x1 = points[i]
            val y1 = points[i + 1]
            val x2 = points[(i + 2) % points.size]
            val y2 = points[(i + 3) % points.size]
            sum += x1 * y2 - x2 * y1
        }
        return abs(sum) / 2.0
    }
}

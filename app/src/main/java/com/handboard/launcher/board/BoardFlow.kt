package com.handboard.launcher.board

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Where the tiles and widgets of one leaf go. They come in the order they are saved in, and each takes the first free place it fits in,
 * from left to right and from the top. An app or folder takes one cell, a widget a block of cells. Pure rules, no Android imports.
 */
object BoardFlow {
    data class Size(val w: Int, val h: Int) {
        val single get() = w == 1 && h == 1
    }
    data class Spot(val col: Int, val row: Int, val w: Int, val h: Int) {
        fun covers(c: Int, r: Int) = c in col until col + w && r in row until row + h
    }
    val ONE = Size(1, 1)

    /** A widget is never bigger than the leaf. */
    fun trim(s: Size, cols: Int, rows: Int) = Size(s.w.coerceIn(1, cols), s.h.coerceIn(1, rows))

    /** One spot for every size, in the same order. What does not fit into [rows] gets a row below them. */
    fun place(sizes: List<Size>, cols: Int, rows: Int): List<Spot> {
        if (sizes.all { it.single }) return sizes.indices.map { Spot(it % cols, it / cols, 1, 1) }
        val taken = HashSet<Int>()
        return sizes.map { wanted ->
            val s = trim(wanted, cols, rows); var at = 0
            while (true) {
                val c = at % cols; val r = at / cols
                if (c + s.w <= cols && (r >= rows || r + s.h <= rows) && (0 until s.h).all { y -> (0 until s.w).all { x -> (r + y) * cols + c + x !in taken } }) {
                    for (y in 0 until s.h) for (x in 0 until s.w) taken.add((r + y) * cols + c + x)
                    return@map Spot(c, r, s.w, s.h)
                }
                at++
            }
            @Suppress("UNREACHABLE_CODE") Spot(0, 0, 1, 1)
        }
    }

    fun fits(sizes: List<Size>, cols: Int, rows: Int): Boolean =
        if (sizes.all { it.single }) sizes.size <= cols * rows else place(sizes, cols, rows).all { it.row + it.h <= rows }

    /** The last place up to [at] where a widget still fits on the page after the tiles before it. */
    fun seat(before: List<Size>, at: Int, widget: Size, cols: Int, rows: Int): Int {
        var i = at.coerceIn(0, before.size)
        while (i > 0 && !fits(before.take(i) + widget, cols, rows)) i--
        return i
    }

    /** A page that is too full: its widgets stay and move up as far as they must, so it is apps that go to the next page. */
    fun <T> widgetsFirst(page: List<T>, cols: Int, rows: Int, size: (T) -> Size): List<T> {
        if (page.all { size(it).single } || fits(page.map(size), cols, rows)) return page
        val out = page.toMutableList()
        for (w in page.filter { !size(it).single }) {
            val k = out.indexOfFirst { it === w }; out.removeAt(k)
            out.add(seat(out.map(size), k, size(w), cols, rows), w)
        }
        return out
    }

    /** Cells a widget needs for [px] of its own when a cell comes every [pitch] and is [tile] big. */
    fun cells(px: Float, pitch: Float, tile: Float, max: Int): Int = ceil((px - tile) / pitch - 0.12f).toInt().plus(1).coerceIn(1, maxOf(1, max))

    /** Cells under a finger that pulls the edge of a widget to [px] from its other edge. */
    fun pulled(px: Float, pitch: Float, tile: Float, max: Int): Int = floor((px - tile) / pitch + 0.5f).toInt().plus(1).coerceIn(1, maxOf(1, max))

    // ---- how the sizes are saved: "id:w:h" with ";" between ----
    fun parse(saved: String?): Map<Int, Size> = saved.orEmpty().split(";").mapNotNull { e ->
        val p = e.split(":").map { it.toIntOrNull() }
        if (p.size == 3 && p.all { it != null && it >= 0 }) p[0]!! to Size(maxOf(1, p[1]!!), maxOf(1, p[2]!!)) else null
    }.toMap()
    fun encode(sizes: Map<Int, Size>): String = sizes.entries.joinToString(";") { "${it.key}:${it.value.w}:${it.value.h}" }

    const val KEY = "homeWidgets"
    fun token(id: Int) = "w:$id"
    fun idOf(token: String): Int? = if (token.startsWith("w:")) token.drop(2).toIntOrNull() else null
}

package com.handboard.launcher.board

import kotlin.math.floor
import kotlin.math.min

/**
 * Board tablet layout engine. Every size is in dp.
 *
 * Ported line-for-line from the reference's the layout spec (the source of truth).
 * [layout] returns everything needed to draw a home screen. Nothing else in the app
 * computes a position. Verified against the spec's 10 test vectors and the device
 * vector 1006x601 @ nav 32.
 */
object BoardEngine {

    data class TileSet(val t: Int, val th: Int, val label: Int, val rowGap: Int)

    val TILE_SETS = listOf(
        TileSet(68, 72, 24, 24),
        TileSet(64, 68, 24, 24),
        TileSet(60, 64, 24, 24),
        TileSet(56, 60, 24, 20),
        TileSet(56, 60, 24, 12), // very short screens: names on one line
        TileSet(56, 60, 0, 16)   // last resort: names hidden
    )

    const val STATUS = 28
    private const val SHELF = 88
    private const val RAIL = 112
    private const val HALF_MARGIN = 212
    private const val BAND_GAP = 44
    private const val LEAF_MAX = 440
    private const val SPINE_MIN = 22
    private const val SPINE_MAX = 40

    // width breakpoints
    private const val W_FULL3 = 1506
    private const val W_FULL2 = 1124
    private const val W_HALF2 = 954
    private const val W_TWO = 742
    private const val W_HALF1 = 572

    /** Layout result. Doubles mirror the reference's float math (e.g. spine, outer). */
    data class Layout(
        val W: Int, val H: Int, val status: Int,
        val shelf: String, val margin: String, val leaves: Int, val bandRows: Int, val usable: Int,
        val t: Int, val th: Int, val label: Int, val step: Int, val byWidth: Int,
        val L: Int, val m: Double, val g: Int, val rg: Int, val spine: Double, val outer: Double,
        val pitchX: Int, val pitch: Int, val leafH: Int,
        val xs: List<Double>, val leafXs: List<Double>, val marginX: Double,
        val left: Int, val top: Int, val above: Int, val belowPage: Double,
        val underShelf: Int, val underRail: Int, val shelfY: Int
    )

    private fun down4(v: Double): Int = (floor(v / 4.0) * 4).toInt()

    private fun pageHeight(z: TileSet, rowGap: Int): Int = 5 * (z.th + z.label) + 4 * rowGap

    private data class Columns(val margin: String, val leaves: Int)

    private fun columnsFor(width: Int): Columns = when {
        width >= W_FULL3 -> Columns("full", 3)
        width >= W_FULL2 -> Columns("full", 2)
        width >= W_HALF2 -> Columns("half", 2)
        width >= W_TWO -> Columns("below", 2)
        width >= W_HALF1 -> Columns("half", 1)
        else -> Columns("over", 1)
    }

    fun layout(W: Int, H: Int, nav: Int = 24): Layout {
        val a = solve(W, H, nav, null)
        if (a.shelf == "bottom" && a.margin == "half" && a.leaves == 2) {
            val b = solve(W, H, nav, Columns("below", 2))
            if (b.margin == "below") return b
        }
        return a
    }

    private fun solve(W: Int, H: Int, nav: Int, columns: Columns?): Layout {
        // 1. System bars
        val underShelf = if (nav > 24) nav + 8 else 28
        val underRail = if (nav > 24) nav + 8 else 20

        // 2. Dock along the bottom, or a rail at the side
        val shelf =
            if (H - STATUS - SHELF - underShelf >= 36 + pageHeight(TILE_SETS[1], 24)) "bottom" else "rail"
        val width = if (shelf == "rail") W - RAIL else W
        val left = if (shelf == "rail") RAIL else 0

        // 3. Columns
        val c = columns ?: columnsFor(width)

        val half = if (c.margin == "half") HALF_MARGIN else 0
        val count = if (c.margin == "full") c.leaves + 1 else c.leaves

        // 4 and 5. Leaf width, spine, outer edges
        val avail = width - half
        val L = min(LEAF_MAX, down4((avail - SPINE_MIN.toDouble() * (count - 1)) / count))
        val slack = (avail - count * L).toDouble()
        val spine = if (count > 1) min(SPINE_MAX.toDouble(), slack / (count - 1)) else 0.0
        val outer = (slack - spine * (count - 1)) / 2.0

        // 6. Tile size: from the leaf width, then smaller if five rows do not fit
        val room = if (shelf == "bottom") H - STATUS - SHELF - underShelf else H - STATUS - underRail
        val minFree = if (shelf == "bottom") 36 else 4
        val byWidth = if (L >= 388) 0 else if (L >= 372) 1 else 2
        var zi = byWidth
        while (zi < TILE_SETS.size - 1 &&
            room - pageHeight(TILE_SETS[zi], TILE_SETS[zi].rowGap) < minFree
        ) zi++

        val z = TILE_SETS[zi]

        // 7. Gutter (mirror JS for-of: keep last g,m if none reaches inner margin >= 22)
        var g = 44
        var m = 0.0
        for (cand in intArrayOf(44, 40, 36, 32, 28, 24, 20)) {
            g = cand
            m = (L - 4 * z.t - 3 * g) / 2.0
            if (m >= 22) break
        }

        // 3, continued. The Margin goes below when two rows or more fit there
        var margin = c.margin
        var bandRows = 0
        fun band(rg: Int, rows: Int): Int = if (rows != 0) BAND_GAP + rows * (z.th + z.label + rg) - rg else 0
        if (c.margin == "below") {
            margin = "over"
            if (shelf == "bottom") {
                for (rows in intArrayOf(5, 4, 3, 2)) {
                    if (room - pageHeight(z, z.rowGap) - band(z.rowGap, rows) >= minFree) {
                        bandRows = rows; margin = "below"; break
                    }
                }
            }
        }

        // 8 and 9. Row gap grows to match the gutter, then further if there is a lot of room
        var rg = z.rowGap
        fun free(gap: Int): Int = room - pageHeight(z, gap) - band(gap, bandRows)
        if (zi < 4) {
            while (rg + 4 <= g && free(rg + 4) >= minFree + (if (shelf == "rail") 12 else 4)) rg += 4
            while (rg + 4 <= 48 && free(rg + 4) >= 128) rg += 4
        }

        // 10. What is left goes equally above and below
        val rest = free(rg)
        val above = if (shelf == "bottom" || rest > 40) floor(rest / 2.0).toInt() else rest
        val xs = (0 until count).map { i -> left + half + outer + i * (L + spine) }

        return Layout(
            W = W, H = H, status = STATUS, shelf = shelf, margin = margin, leaves = c.leaves,
            bandRows = bandRows, usable = width,
            t = z.t, th = z.th, label = z.label, step = zi, byWidth = byWidth,
            L = L, m = m, g = g, rg = rg, spine = spine, outer = outer,
            pitchX = z.t + g, pitch = z.th + z.label + rg, leafH = pageHeight(z, rg),
            xs = xs,
            leafXs = if (margin == "full") xs.drop(1) else xs,
            marginX = if (margin == "full") xs[0] + m else (left + 24).toDouble(),
            left = left, top = STATUS + above, above = above, belowPage = rest - above.toDouble(),
            underShelf = underShelf, underRail = underRail, shelfY = H - underShelf - SHELF
        )
    }
}

enum class BoardMutationKind { MOVE, DELETE, AUTO_TIDY }
data class BoardUndoEntry(val kind: BoardMutationKind, val label: String, val timestampMs: Long)
/** The layout undo restores: tile order and folder contents, deep-copied. */
data class BoardUndoState(val tokens: List<String>, val folders: Map<String, List<String>>)
data class BoardUndoResult(val reverted: Boolean, val kind: BoardMutationKind?, val elapsedMs: Long, val board: BoardUndoState? = null)

private var undoSnapshot: BoardUndoState? = null
private var undoEntry: BoardUndoEntry? = null

private fun deepCopy(s: BoardUndoState) = BoardUndoState(s.tokens.toList(), s.folders.mapValues { it.value.toList() })

/** Keeps one snapshot of the board before an accepted mutation; a new one replaces it. */
@Suppress("UnusedReceiverParameter")
fun BoardEngine.captureUndoPoint(kind: BoardMutationKind, label: String, nowMs: Long, board: BoardUndoState) {
    undoSnapshot = deepCopy(board)
    undoEntry = BoardUndoEntry(kind, label, nowMs)
}

/** Records the folder state before an auto-tidy collapse. */
fun BoardEngine.recordAutoTidyUndo(folderId: String, nowMs: Long, board: BoardUndoState) =
    captureUndoPoint(BoardMutationKind.AUTO_TIDY, "Folder $folderId tidied", nowMs, board)

/** The entry that undo would revert, or null. */
@Suppress("UnusedReceiverParameter")
fun BoardEngine.peekUndoEntry(): BoardUndoEntry? = undoEntry

/** True while one snapshot is held. */
@Suppress("UnusedReceiverParameter")
fun BoardEngine.canUndo(): Boolean = undoSnapshot != null

/** Returns the snapshot as a copy and clears the entry. The caller saves result.board. */
@Suppress("UNUSED_PARAMETER", "UnusedReceiverParameter")
fun BoardEngine.undoLastMutation(nowMs: Long): BoardUndoResult {
    val start = System.nanoTime()
    val snap = undoSnapshot
    val entry = undoEntry
    if (snap == null || entry == null) return BoardUndoResult(false, null, 0L)
    undoSnapshot = null
    undoEntry = null
    val board = deepCopy(snap)
    return BoardUndoResult(true, entry.kind, (System.nanoTime() - start) / 1_000_000L, board)
}

/** Forgets the snapshot; the board is not changed. */
@Suppress("UnusedReceiverParameter")
fun BoardEngine.clearUndoHistory() {
    undoSnapshot = null
    undoEntry = null
}

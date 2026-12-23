package com.handboard.launcher.board

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.core.graphics.PathParser
import java.util.Calendar
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Board bitmap icon renderer. Ported from bitmap() in the Board spec.
 *
 * Each app rasterises once to a 34 x 36 grid of 2 dp cells, drawn in the classic 16 colours:
 * stepped corner (cut), black edge, bevel bands, 2x2 checker dither, and a Phosphor glyph
 * rasterised at 22 x 22 then thresholded. Calendar (CAL) and Clock (CLK) are code-drawn.
 */
object BoardArt {

    const val C = 34
    const val R = 36

    // classic 16-colour palette (the spec uses #0000D3 for tile art, not the picker's #0000D4).
    private val PAL: List<DoubleArray> = listOf(
        "#FFFFFF", "#FBF305", "#FF6403", "#DD0806", "#F20884", "#4600A5", "#0000D3", "#02ABEA",
        "#1FB714", "#006412", "#562C05", "#90713A", "#C0C0C0", "#808080", "#404040", "#000000"
    ).map { parse(it) }

    private fun parse(hIn: String): DoubleArray {
        var h = hIn
        if (h.length == 4) h = "#" + h.substring(1).map { "$it$it" }.joinToString("")
        return doubleArrayOf(
            h.substring(1, 3).toInt(16).toDouble(),
            h.substring(3, 5).toInt(16).toDouble(),
            h.substring(5, 7).toInt(16).toDouble()
        )
    }

    private fun near(c: DoubleArray): DoubleArray {
        var best = Double.MAX_VALUE
        var bp = PAL[0]
        for (p in PAL) {
            val d = (p[0] - c[0]) * (p[0] - c[0]) + (p[1] - c[1]) * (p[1] - c[1]) + (p[2] - c[2]) * (p[2] - c[2])
            if (d < best) { best = d; bp = p }
        }
        return bp
    }

    private fun mix(c: DoubleArray, t: DoubleArray, k: Double): DoubleArray =
        doubleArrayOf(c[0] + (t[0] - c[0]) * k, c[1] + (t[1] - c[1]) * k, c[2] + (t[2] - c[2]) * k)

    private fun lumOf(c: DoubleArray): Double = (c[0] * .299 + c[1] * .587 + c[2] * .114) / 255.0

    private fun argb(c: DoubleArray): Int =
        Color.rgb(c[0].roundToInt().coerceIn(0, 255), c[1].roundToInt().coerceIn(0, 255), c[2].roundToInt().coerceIn(0, 255))

    // 5x7 bitmap digits for the Calendar "21"
    private val DIGITS: Map<Char, Array<String>> = mapOf(
        '2' to arrayOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '1' to arrayOf("00100", "01100", "00100", "00100", "00100", "00100", "01110")
    )

    private val W = doubleArrayOf(255.0, 255.0, 255.0)
    private val K = doubleArrayOf(0.0, 0.0, 0.0)

    /** Rasterise a Phosphor path (256 grid) to an NxN alpha grid (0..1), antialiased. */
    private fun glyphAlpha(pathData: String, n: Int): FloatArray {
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = PathParser.createPathFromPathData(pathData)
        val mtx = android.graphics.Matrix()
        mtx.setScale(n / 256f, n / 256f)
        p.transform(mtx)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.BLACK }
        cv.drawPath(p, paint)
        val px = IntArray(n * n)
        bmp.getPixels(px, 0, n, 0, 0, n, n)
        bmp.recycle()
        val a = FloatArray(n * n)
        for (i in px.indices) a[i] = Color.alpha(px[i]) / 255f
        return a
    }

    /** Compute the 34x36 cell grid for an app. Returns ARGB ints; 0 means empty (transparent). */
    fun cells(name: String): IntArray {
        val entry = BoardArtData.APPS[name]
        // Fallback for installed apps with no APPS entry: first letter on a grey tile.
        val g = entry?.first ?: "LETTER:" + (name.trim().firstOrNull()?.uppercaseChar() ?: '?')
        val bgH = entry?.second ?: "#C0C0C0"
        val fgH = entry?.third ?: "#000000"

        val cell = arrayOfNulls<DoubleArray>(C * R)
        fun at(x: Int, y: Int) = y * C + x

        var bg = near(parse(bgH))
        if (lumOf(parse(bgH)) > .9) bg = doubleArrayOf(250.0, 245.0, 225.0)
        val hi = mix(bg, W, .5)
        val hi2 = mix(bg, W, .22)
        val lo = mix(bg, K, if (lumOf(bg) > .75) .12 else .26)
        val lo2 = mix(bg, K, if (lumOf(bg) > .75) .35 else .5)
        val ink = mix(bg, K, .8)

        fun cut(x: Int, y: Int) = min(x, C - 1 - x) + min(y, R - 1 - y) < 2
        fun inside(x: Int, y: Int) = x in 0 until C && y in 0 until R && !cut(x, y)
        fun chk(x: Int, y: Int, p: DoubleArray, q: DoubleArray) = if ((x + y) and 1 == 1) p else q

        for (y in 0 until R) for (x in 0 until C) {
            if (!inside(x, y)) continue
            val edge = !(inside(x + 1, y) && inside(x - 1, y) && inside(x, y + 1) && inside(x, y - 1))
            if (edge) { cell[at(x, y)] = K; continue }
            val t = (y - 1).toDouble() / (R - 3)
            var c = if (t < .1) hi2 else if (t < .17) chk(x, y, hi2, bg) else if (t < .6) bg
            else if (t < .7) chk(x, y, bg, lo) else lo
            if (x == 1 || y == 1) c = hi else if (x == C - 2 || y == R - 2) c = lo2
            cell[at(x, y)] = c
        }

        fun put(x: Int, y: Int, c: DoubleArray) {
            if (x > 1 && y > 1 && x < C - 2 && y < R - 2) cell[at(x, y)] = c
        }

        when {
            g == "CAL" -> {
                val red = PAL[3]; val page = doubleArrayOf(250.0, 245.0, 225.0)
                for (y in 3 until R - 3) for (x in 3 until C - 3)
                    put(x, y, if (y < 10) (if (y == 3) mix(red, W, .45) else if (y > 8) mix(red, K, .3) else red)
                    else if (y > R - 6) chk(x, y, page, mix(page, K, .12)) else page)
                for (y in 3 until R - 3) { put(3, y, K); put(C - 4, y, K) }
                for (x in 3 until C - 3) { put(x, 3, K); put(x, R - 4, K) }
                // today's date: light drop then black, two-pass like the reference
                val day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH).toString()
                val xs = if (day.length == 1) intArrayOf(13) else intArrayOf(7, 19)
                day.forEachIndexed { k, ch ->
                    (LETTERS[ch] ?: return@forEachIndexed).forEachIndexed { j, row ->
                        row.forEachIndexed { i, v -> if (v == '1') for (dy in 0..1) for (dx in 0..1)
                            put(xs[k] + i * 2 + dx + 1, 13 + j * 2 + dy + 1, doubleArrayOf(170.0, 160.0, 130.0)) }
                    }
                }
                day.forEachIndexed { k, ch ->
                    (LETTERS[ch] ?: return@forEachIndexed).forEachIndexed { j, row ->
                        row.forEachIndexed { i, v -> if (v == '1') for (dy in 0..1) for (dx in 0..1)
                            put(xs[k] + i * 2 + dx, 13 + j * 2 + dy, K) }
                    }
                }
            }
            g == "CLK" -> {
                val cx0 = 16.5; val cy0 = 17.5; val paper = doubleArrayOf(250.0, 245.0, 225.0)
                for (y in 2 until R - 2) for (x in 2 until C - 2) {
                    val d = hypot(x - cx0, y - cy0)
                    if (d <= 12.2) put(x, y, if (d > 11.2) K else if (d > 10.2 && (x + y) and 1 == 1) mix(paper, K, .25) else paper)
                }
                for (i in 0 until 12) {
                    val a = i * Math.PI / 6; val big = i % 3 == 0; val r0 = if (big) 8.0 else 9.2
                    var k = r0
                    while (k <= 10) { put((cx0 + Math.sin(a) * k).roundToInt(), (cy0 - Math.cos(a) * k).roundToInt(), K); k += .5 }
                }
                drawHands(cell, ::put)
            }
            g.startsWith("LETTER:") -> {
                // Installed-app fallback: center the first letter as a blocky glyph.
                drawLetter(g.substring(7), fgH, bg, lo2, hi, ink, ::put)
            }
            else -> {
                val n = 22
                val a = glyphAlpha(BoardArtData.ICONS[g] ?: BoardArtData.ICONS["squares-four"]!!, n)
                fun aAt(x: Int, y: Int): Float = if (x in 0 until n && y in 0 until n) a[y * n + x] else 0f
                fun s(x: Int, y: Int): Boolean { val v = aAt(x, y); return v >= .55f || (v >= .25f && ((x + y) and 1) == 0) }
                val ox = 6; val oy = 7
                val fg = if (lumOf(parse(fgH)) > .85) W else near(parse(fgH))
                val light = lumOf(fg) > .5
                for (y in -2 until n + 2) for (x in -2 until n + 2) {
                    if (s(x, y)) continue
                    val nb = s(x + 1, y) || s(x - 1, y) || s(x, y + 1) || s(x, y - 1)
                    if (nb && light) put(x + ox, y + oy, ink)
                    else if (s(x - 1, y - 1)) put(x + ox, y + oy, if (light) lo2 else hi)
                }
                for (y in 0 until n) for (x in 0 until n) if (s(x, y)) {
                    var c = fg
                    val top = !s(x, y - 1) || !s(x - 1, y)
                    val bot = !s(x, y + 1) || !s(x + 1, y)
                    if (light && bot && !top) c = mix(fg, K, .3) else if (!light && top && !bot) c = mix(fg, W, .3)
                    put(x + ox, y + oy, c)
                }
            }
        }

        val out = IntArray(C * R)
        for (i in cell.indices) out[i] = cell[i]?.let { argb(it) } ?: 0
        return out
    }

    private fun drawHands(cell: Array<DoubleArray?>, put: (Int, Int, DoubleArray) -> Unit) {
        val cal = Calendar.getInstance()
        val cx = 16; val cy = 17
        // chunky pixel-stepped hands (2 cells wide), snapped to the grid
        fun line(len: Int, ang: Double, thick: Boolean, col: DoubleArray) {
            var k = 0
            while (k <= len * 2) {
                val x = (cx + Math.sin(ang) * k / 2).roundToInt()
                val y = (cy - Math.cos(ang) * k / 2).roundToInt()
                put(x, y, col); put(x + 1, y, col)
                if (thick) { put(x, y + 1, col); put(x + 1, y + 1, col) }
                k++
            }
        }
        val h = (cal.get(Calendar.HOUR_OF_DAY) % 12) + cal.get(Calendar.MINUTE) / 60.0
        val m = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60.0
        val s = cal.get(Calendar.SECOND)
        line(5, h / 6 * Math.PI, true, K)   // hour: thick
        line(8, m / 30 * Math.PI, false, K) // minute
        line(9, s / 30.0 * Math.PI, false, PAL[3]) // second, pixel red
        // solid square hub
        for (dy in -1..1) for (dx in -1..1) put(cx + dx, cy + dy, K)
    }

    private fun drawLetter(
        ch: String, fgH: String, bg: DoubleArray, lo2: DoubleArray, hi: DoubleArray,
        ink: DoubleArray, put: (Int, Int, DoubleArray) -> Unit
    ) {
        // Minimal 5x7 letter block; good-enough fallback until a pixel glyph atlas is wired in.
        val fg = if (lumOf(parse(fgH)) > .85) W else near(parse(fgH))
        val rows = letterRows(ch.firstOrNull() ?: '?')
        val x0 = 12; val y0 = 11
        rows.forEachIndexed { j, row ->
            row.forEachIndexed { i, v -> if (v == '1') for (dy in 0..1) for (dx in 0..1) put(x0 + i * 2 + dx, y0 + j * 2 + dy, fg) }
        }
    }

    // Tiny uppercase font for the fallback letter tile (A–Z, digits, fallback '?').
    private fun letterRows(c: Char): Array<String> = LETTERS[c] ?: LETTERS['?']!!

    /** Draw an app tile (34x36 cells) into [canvas] at the given device-pixel rect, nearest-neighbour. */
    fun drawTile(canvas: Canvas, name: String, left: Float, top: Float, w: Float, h: Float, cache: Boolean = true) {
        val bmp = tileBitmap(name, cache)
        val src = Rect(0, 0, C, R)
        val dst = RectF(left, top, left + w, top + h)
        canvas.drawBitmap(bmp, src, dst, TILE_PAINT)
    }

    private val TILE_PAINT = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val tileCache = HashMap<String, Bitmap>()

    /** True if this app renders a live, ticking face (the Clock) that must redraw each second. */
    fun isLive(name: String): Boolean = BoardArtData.APPS[name]?.first == "CLK"

    fun tileBitmap(name: String, cache: Boolean = true): Bitmap {
        val live = isLive(name)
        if (!live) tileCache[name]?.let { if (cache) return it }
        val px = cells(name)
        val bmp = Bitmap.createBitmap(C, R, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, C, 0, 0, C, R)
        if (cache && !live) tileCache[name] = bmp
        return bmp
    }

    fun clearCache() { tileCache.values.forEach { it.recycle() }; tileCache.clear(); nativeCache.clear() }

    /** The shape chosen in Settings, Look and feel, Icon style. THEME draws the tiles as they are. */
    var iconShape: BoardIconShape.Shape = BoardIconShape.Shape.THEME
        set(v) { if (field != v) { field = v; shapes.clear() } }
    private val shapes = HashMap<Long, android.graphics.Path>()                 // the outline for every tile size on screen
    private val shapeEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.BLACK }

    private val folderShapes = HashMap<BoardIconShape.Shape, HashMap<Long, android.graphics.Path>>()
    private fun shapeFor(kind: BoardIconShape.Shape, w: Float, h: Float): android.graphics.Path = (if (kind == iconShape) shapes else folderShapes.getOrPut(kind) { HashMap() }).getOrPut(w.toRawBits().toLong() shl 32 or h.toRawBits().toLong()) {
        if (shapes.size > 24) shapes.clear(); if ((folderShapes[kind]?.size ?: 0) > 24) folderShapes[kind]?.clear()                                     // sizes that a slider ran through
        val pts = BoardIconShape.outline(kind); val p = android.graphics.Path()
        for (i in pts.indices step 2) { val x = (pts[i] * w).toFloat(); val y = ((h - w) / 2 + pts[i + 1] * w).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
        p.close(); p
    }

    /** Draws a tile in the chosen shape: a little bigger than the shape, so the square frame of the tile is outside, and with an edge of its own. */
    fun clipped(canvas: Canvas, left: Float, top: Float, w: Float, h: Float, grow: Float = GROW, shape: BoardIconShape.Shape = iconShape, body: () -> Unit) {
        if (shape == BoardIconShape.Shape.THEME) { body(); return }
        val p = shapeFor(shape, w, h); val at = canvas.save()
        canvas.translate(left, top)
        val inside = canvas.save()
        canvas.clipPath(p); canvas.scale(grow, grow, w / 2, h / 2); canvas.translate(-left, -top)
        body()
        canvas.restoreToCount(inside)
        shapeEdge.strokeWidth = maxOf(1f, w / 34f); canvas.drawPath(p, shapeEdge)
        canvas.restoreToCount(at)
    }
    private const val GROW = 1.12f

    // ---- real installed apps: quantise the app icon into a Board tile ----
    private fun cutCell(x: Int, y: Int) = min(x, C - 1 - x) + min(y, R - 1 - y) < 2
    private fun insideCell(x: Int, y: Int) = x in 0 until C && y in 0 until R && !cutCell(x, y)
    private val BAYER = arrayOf(intArrayOf(0, 2), intArrayOf(3, 1))

    /**
     * Render an installed app into a Board tile matching the hand-glyph recipe: a solid palette
     * background field (bevel + black edge + stepped corner) with the app's foreground mark inset
     * and quantised on top. The app's own background is dropped; flat areas are never dithered.
     */
    fun cellsFromDrawable(d: android.graphics.drawable.Drawable): IntArray {
        val n = 24
        val ib = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, n, n); d.draw(Canvas(ib))
        val ip = IntArray(n * n); ib.getPixels(ip, 0, n, 0, 0, n, n); ib.recycle()

        // Background sample = average of the border ring (the app's field colour).
        var br = 0.0; var bgc = 0.0; var bb = 0.0; var bn = 0
        for (i in 0 until n) for (j in intArrayOf(0, n - 1)) {
            for (p in intArrayOf(ip[i * n + j], ip[j * n + i])) if (Color.alpha(p) >= 100) {
                br += Color.red(p); bgc += Color.green(p); bb += Color.blue(p); bn++
            }
        }
        val sample = if (bn > 0) doubleArrayOf(br / bn, bgc / bn, bb / bn) else doubleArrayOf(216.0, 216.0, 216.0)
        var bg = near(sample)
        if (lumOf(sample) > .9) bg = doubleArrayOf(250.0, 245.0, 225.0) // near-white -> cream field

        val hi = mix(bg, W, .5)
        val lo2 = mix(bg, K, if (lumOf(bg) > .75) .35 else .5)

        val cell = arrayOfNulls<DoubleArray>(C * R)
        // Flat solid field + black edge + single-pixel bevel (highlight top-left, shade bottom-right).
        for (y in 0 until R) for (x in 0 until C) {
            if (!insideCell(x, y)) continue
            val edge = !(insideCell(x + 1, y) && insideCell(x - 1, y) && insideCell(x, y + 1) && insideCell(x, y - 1))
            if (edge) { cell[y * C + x] = K; continue }
            cell[y * C + x] = if (x == 1 || y == 1) hi else if (x == C - 2 || y == R - 2) lo2 else bg
        }
        // Foreground mark inset, snapped to the palette (no dither on flat marks).
        val ox = (C - n) / 2; val oy = (R - n) / 2
        for (iy in 0 until n) for (ix in 0 until n) {
            val p = ip[iy * n + ix]
            if (Color.alpha(p) < 100) continue
            val cr = Color.red(p).toDouble(); val cg = Color.green(p).toDouble(); val cbl = Color.blue(p).toDouble()
            val dist = (cr - sample[0]) * (cr - sample[0]) + (cg - sample[1]) * (cg - sample[1]) + (cbl - sample[2]) * (cbl - sample[2])
            if (dist < 2000) continue // close to the field colour -> leave the field (no smudge)
            val x = ix + ox; val y = iy + oy
            if (x <= 1 || y <= 1 || x >= C - 2 || y >= R - 2) continue
            cell[y * C + x] = near(doubleArrayOf(cr, cg, cbl))
        }
        val out = IntArray(C * R)
        for (i in cell.indices) out[i] = cell[i]?.let { argb(it) } ?: 0
        return out
    }

    private val realCache = HashMap<String, Bitmap>()
    fun realBitmap(key: String, d: android.graphics.drawable.Drawable): Bitmap =
        realCache[key] ?: run {
            val px = cellsFromDrawable(d)
            Bitmap.createBitmap(C, R, Bitmap.Config.ARGB_8888).also { it.setPixels(px, 0, C, 0, 0, C, R); realCache[key] = it }
        }

    fun drawRealTile(canvas: Canvas, key: String, d: android.graphics.drawable.Drawable, left: Float, top: Float, w: Float, h: Float) {
        canvas.drawBitmap(realBitmap(key, d), Rect(0, 0, C, R), RectF(left, top, left + w, top + h), TILE_PAINT)
    }

    /** A single Phosphor glyph rasterised to a solid-colour bitmap (for small UI icons like the search magnifier). */
    fun glyphBitmap(key: String, size: Int, color: Int): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val path = BoardArtData.ICONS[key] ?: return b
        val p = androidx.core.graphics.PathParser.createPathFromPathData(path)
        val m = android.graphics.Matrix(); m.setScale(size / 256f, size / 256f); p.transform(m)
        Canvas(b).drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL })
        return b
    }

    /** Draw an app's tile (known glyph or quantised real icon) at a rect — used by the Index. */
    private val packDst = RectF()

    /** One drawn icon with the icon treatment of the theme. */
    fun drawGlyphTile(canvas: Canvas, name: String, left: Float, top: Float, w: Float, h: Float) {
        clipped(canvas, left, top, w, h) {
            TILE_PAINT.colorFilter = BoardKitArt.tileFilter()
            drawTile(canvas, name, left, top, w, h)
            TILE_PAINT.colorFilter = null
            BoardKitArt.tileShine(canvas, left, top, w, h)
        }
    }

    /** How app tiles are drawn (Look and feel, Icon style); set by BoardLauncherView.applyPrefs(). */
    var iconLook: BoardIconLook.Look = BoardIconLook.Look()
        set(v) {
            if (v != field) nativeCache.clear()
            field = v
            themedPaint.colorFilter = if (v.themed) android.graphics.ColorMatrixColorFilter(BoardIconLook.duotone(BoardTheme.ink, BoardTheme.paper)) else null
        }
    private val nativeCache = android.util.SparseArray<HashMap<String, Bitmap>>()
    private var nativeShape: BoardIconShape.Shape? = null
    private val themedPaint = android.graphics.Paint()
    private val nativePaint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    private val nativeDst = android.graphics.RectF()

    /** The app's own icon at size px, clipped to iconShape, framed on the legacy background when the look says so; cached. */
    fun nativeBitmap(key: String, d: android.graphics.drawable.Drawable, size: Int): Bitmap {
        if (nativeShape != iconShape) { nativeCache.clear(); nativeShape = iconShape }
        val bySize = nativeCache.get(size) ?: HashMap<String, Bitmap>().also { nativeCache.put(size, it) }
        bySize[key]?.let { return it }
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val old = d.copyBounds()
        val framed = BoardIconLook.framesLegacy(iconLook, d is android.graphics.drawable.AdaptiveIconDrawable)
        clipped(c, 0f, 0f, size.toFloat(), size.toFloat()) {
            if (framed) {
                c.drawColor(iconLook.background)
                val i = BoardIconLook.inset(size.toFloat()).toInt()
                d.setBounds(i, i, size - i, size - i)
            } else d.setBounds(0, 0, size, size)
            d.draw(c)
        }
        d.bounds = old
        bySize[key] = bmp
        return bmp
    }

    /** Draws the app's own icon into the tile rect; no allocation after the first draw. */
    fun drawNativeTile(canvas: Canvas, key: String, d: android.graphics.drawable.Drawable, left: Float, top: Float, w: Float, h: Float) {
        val bmp = nativeBitmap(key, d, BoardIconLook.bitmapPx(maxOf(w, h)))
        nativeDst.set(left, top, left + w, top + h)
        canvas.drawBitmap(bmp, null, nativeDst, nativePaint)
    }

    /** One drawn icon with the icon treatment of the theme. */
    private fun drawAppToday(canvas: Canvas, label: String, pkg: String, icon: android.graphics.drawable.Drawable, left: Float, top: Float, w: Float, h: Float) {
        val own = BoardIconOverride.chosen(pkg)
        val packIcon = if (own == null) BoardIconPacks.iconFor(pkg) else null
        if (packIcon != null) {
            packDst.set(left, top, left + w, top + h)
            canvas.drawBitmap(packIcon, null, packDst, TILE_PAINT)
            return
        }
        val g = own ?: knownGlyph(label)
        clipped(canvas, left, top, w, h) {
            TILE_PAINT.colorFilter = BoardKitArt.tileFilter()          // the style kit's icon treatment; null for the older themes
            if (g != null) drawTile(canvas, g, left, top, w, h)
            else drawRealTile(canvas, pkg, icon, left, top, w, h)
            TILE_PAINT.colorFilter = null
            BoardKitArt.tileShine(canvas, left, top, w, h)
        }
    }

    fun drawApp(canvas: Canvas, label: String, pkg: String, icon: android.graphics.drawable.Drawable, left: Float, top: Float, w: Float, h: Float) {
        val look = iconLook
        if (BoardIconLook.drawsToday(look)) { drawAppToday(canvas, label, pkg, icon, left, top, w, h); return }
        val save = if (look.themed) canvas.saveLayer(left, top, left + w, top + h, themedPaint) else -1
        if (BoardIconOverride.chosen(pkg) == null && BoardIconPacks.iconFor(pkg) == null &&
            BoardIconLook.drawsReal(look, icon is android.graphics.drawable.AdaptiveIconDrawable)) drawNativeTile(canvas, pkg, icon, left, top, w, h)
        else drawAppToday(canvas, label, pkg, icon, left, top, w, h)
        if (save >= 0) canvas.restoreToCount(save)
    }

    // Map real installed apps to the styled Board glyph set (keyword -> APPS key). Specific first.
    private val ALIAS: List<Pair<String, String>> = listOf(
        "chrome" to "Browser", "silk" to "Browser", "firefox" to "Browser", "edge" to "Browser", "browser" to "Browser", "safari" to "Browser",
        "gmail" to "Mail", "outlook" to "Mail", "mail" to "Mail",
        "youtube" to "Video", // other streaming apps keep their own (flat-quantised) brand tiles so they stay distinguishable
        "find hub" to "Maps", "maps" to "Maps", "map" to "Maps", "navigation" to "Maps",
        "messages" to "Messages", "message" to "Messages", "whatsapp" to "Messages", "telegram" to "Messages", "signal" to "Messages", "sms" to "Messages", "messenger" to "Messages",
        "amazon photos" to "Photos", "photos" to "Photos", "photo" to "Photos", "gallery" to "Photos", "resplash" to "Photos",
        "amazon music" to "Music", "spotify" to "Music", "music" to "Music",
        "podcast" to "Podcasts",
        "contacts" to "Contacts", "contact" to "Contacts", "people" to "Contacts",
        "settings" to "Settings", "setting" to "Settings",
        "clock" to "Clock",
        "calendar" to "Calendar", "calen" to "Calendar",
        "camera" to "Camera",
        "calculator" to "Calculator",
        "kindle" to "Books", "books" to "Books", "book" to "Books",
        "reader" to "Reader",
        "audible" to "Podcasts",
        "amazon shopping" to "Groceries", "shopping" to "Groceries", "shop" to "Groceries", "cart" to "Groceries",
        "play store" to "Market", "google play" to "Market", "app store" to "Market", "appstore" to "Market", "store" to "Market",
        "amazon alexa" to "Voice", "alexa" to "Voice", "assistant" to "Voice", "voice access" to "Voice", "voice" to "Voice",
        "weather" to "Weather",
        "health" to "Health", "fitness" to "Health", "fit" to "Health",
        "wallet" to "Wallet", "pay" to "Wallet",
        "bank" to "Bank", "finance" to "Bank",
        "translate" to "Translate",
        "chatgpt" to "Chat", "gpt" to "Chat", "claude" to "Chat", "chat" to "Chat", // Meet/Zoom are video-calling -> keep real camera icon, not a chat bubble
        "tips" to "Lights", "light" to "Lights",
        "recorder" to "Recorder", "record" to "Recorder",
        "scanner" to "Scanner", "scan" to "Scanner",
        "travel" to "Travel", "flight" to "Travel", "trip" to "Travel",
        "notes" to "Notes", "note" to "Notes", "keep" to "Notes",
        "drive" to "Files", "dropbox" to "Files", "files" to "Files", "file" to "Files", "folder" to "Files",
        "stocks" to "Stocks", "stock" to "Stocks",
        "budget" to "Budget",
        "garden" to "Garden", "plant" to "Garden",
        "timer" to "Timer",
        "alarm" to "Alarm",
        "sleep" to "Sleep",
        "tickets" to "Tickets", "ticket" to "Tickets",
        "recipe" to "Recipes", "cook" to "Recipes",
        "transit" to "Transit", "train" to "Transit", "bus" to "Transit",
        "compass" to "Compass",
        "dictionary" to "Dictionary",
        "library" to "Library",
        // Help/Feedback keep their real "?" icon (quantised flat) rather than a misleading books glyph.
    )

    /** Map an installed app to a styled Board glyph (exact APPS name or an alias keyword). */
    fun knownGlyph(label: String): String? {
        if (BoardArtData.APPS.containsKey(label)) return label
        val l = label.lowercase()
        BoardArtData.APPS.keys.firstOrNull { it.lowercase() == l }?.let { return it }
        for ((kw, key) in ALIAS) if (l.contains(kw)) return key
        return null
    }

    private val LETTERS: Map<Char, Array<String>> = buildMap {
        put('?', arrayOf("01110", "10001", "00010", "00100", "00100", "00000", "00100"))
        put('A', arrayOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"))
        put('B', arrayOf("11110", "10001", "11110", "10001", "10001", "10001", "11110"))
        put('C', arrayOf("01110", "10001", "10000", "10000", "10000", "10001", "01110"))
        put('D', arrayOf("11110", "10001", "10001", "10001", "10001", "10001", "11110"))
        put('E', arrayOf("11111", "10000", "11110", "10000", "10000", "10000", "11111"))
        put('F', arrayOf("11111", "10000", "11110", "10000", "10000", "10000", "10000"))
        put('G', arrayOf("01110", "10001", "10000", "10111", "10001", "10001", "01110"))
        put('H', arrayOf("10001", "10001", "11111", "10001", "10001", "10001", "10001"))
        put('I', arrayOf("01110", "00100", "00100", "00100", "00100", "00100", "01110"))
        put('J', arrayOf("00111", "00010", "00010", "00010", "10010", "10010", "01100"))
        put('K', arrayOf("10001", "10010", "11100", "10100", "11100", "10010", "10001"))
        put('L', arrayOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"))
        put('M', arrayOf("10001", "11011", "10101", "10101", "10001", "10001", "10001"))
        put('N', arrayOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"))
        put('O', arrayOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"))
        put('P', arrayOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"))
        put('Q', arrayOf("01110", "10001", "10001", "10001", "10101", "10010", "01101"))
        put('R', arrayOf("11110", "10001", "10001", "11110", "10100", "10010", "10001"))
        put('S', arrayOf("01111", "10000", "10000", "01110", "00001", "00001", "11110"))
        put('T', arrayOf("11111", "00100", "00100", "00100", "00100", "00100", "00100"))
        put('U', arrayOf("10001", "10001", "10001", "10001", "10001", "10001", "01110"))
        put('V', arrayOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"))
        put('W', arrayOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"))
        put('X', arrayOf("10001", "10001", "01010", "00100", "01010", "10001", "10001"))
        put('Y', arrayOf("10001", "10001", "01010", "00100", "00100", "00100", "00100"))
        put('Z', arrayOf("11111", "00001", "00010", "00100", "01000", "10000", "11111"))
        put('0', arrayOf("01110", "10011", "10101", "10101", "11001", "10001", "01110"))
        put('1', arrayOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"))
        put('2', arrayOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"))
        put('3', arrayOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"))
        put('4', arrayOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"))
        put('5', arrayOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"))
        put('6', arrayOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"))
        put('7', arrayOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"))
        put('8', arrayOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"))
        put('9', arrayOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"))
    }
}

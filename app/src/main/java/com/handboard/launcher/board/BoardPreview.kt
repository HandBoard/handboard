package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/**
 * A compact, live Board preview shown at the top of a Settings page. It redraws the current settings
 * in the launcher's own bitmap look, so a change (even a slider step) is reflected immediately.
 * kind ∈ home | icons | badges | night | dock | motion.
 */
@SuppressLint("ViewConstructor")
class BoardPreview(ctx: Context, private val kind: String) : View(ctx) {

    private val d = resources.displayMetrics.density
    private fun dp(v: Number) = v.toFloat() * d
    private val prefs = ctx.getSharedPreferences("board", Context.MODE_PRIVATE)
    private val font = runCatching { Typeface.createFromAsset(ctx.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint().apply { isFilterBitmap = false }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textAlign = Paint.Align.CENTER }
    private val names = listOf("Mail", "Calendar", "Notes", "Maps", "Reader")
    private var t0 = 0L

    private fun gb(k: String, def: Boolean) = prefs.getBoolean(k, def)
    private fun gs(k: String, def: String) = prefs.getString(k, def) ?: def
    private fun gi(k: String, def: Int) = prefs.getInt(k, def)
    private fun col(hex: String, fallback: Int) = runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
    private fun rgbOf(a: IntArray) = Color.rgb(a[0], a[1], a[2])

    override fun onMeasure(w: Int, h: Int) {
        val hgt = when (kind) { "home" -> dp(176); "night" -> dp(150); "dock" -> dp(120); "motion" -> dp(72); else -> dp(132) }
        setMeasuredDimension(View.MeasureSpec.getSize(w), hgt.toInt())
    }

    private fun tile(c: Canvas, name: String, x: Float, y: Float, w: Float) {
        val b = runCatching { BoardArt.tileBitmap(name) }.getOrNull() ?: return
        val dst = RectF(x, y, x + w, y + w * 36f / 34f)
        c.drawBitmap(b, Rect(0, 0, b.width, b.height), dst, bmpPaint)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        when (kind) {
            "icons" -> drawIcons(c, w, h)
            "badges" -> drawBadges(c, w, h)
            "night" -> drawNight(c, w, h)
            "home" -> drawHome(c, w, h)
            "dock" -> drawDock(c, w, h)
            "motion" -> drawMotion(c, w, h)
        }
    }

    private fun drawIcons(c: Canvas, w: Float, h: Float) {
        val labels = gb("labels", true)
        val shadow = gb("set:homeLabelShadow", true)
        val lines = gi("set:homeLabelLines", 2).coerceIn(1, 2)
        val lc = runCatching { Color.parseColor(gs("set:homeLabelColor", "")) }.getOrDefault(BoardKitArt.homeInk() ?: BoardTheme.ink)
        val scale = gi("set:homeIconSize", 100) / 100f
        val tw = dp(40) * scale
        val cols = names.size
        val cellW = w / cols
        val y = dp(14)
        names.forEachIndexed { i, n ->
            val cx = i * cellW + cellW / 2
            tile(c, n, cx - tw / 2, y, tw)
            if (labels) {
                txt.textSize = dp(11)
                val label = if (n == "Reader") "Reader name" else n
                val lns = if (lines == 1) listOf(label) else label.split(" ").let { if (it.size > 1) listOf(it[0], it.drop(1).joinToString(" ")) else listOf(label) }
                lns.take(lines).forEachIndexed { li, ln ->
                    val by = y + tw * 36f / 34f + dp(13) + li * dp(12)
                    if (shadow) { txt.color = BoardKitArt.homeHalo() ?: BoardTheme.halo; for (dx in -1..1) for (dy in -1..1) if (dx != 0 || dy != 0) c.drawText(ln, cx + dx, by + dy, txt) }
                    txt.color = lc; c.drawText(ln, cx, by, txt)
                }
            }
        }
    }

    private fun drawBadges(c: Canvas, w: Float, h: Float) {
        val style = gs("set:badgeStyle", "dot")
        val bc = col(gs("set:badgeColor", "#DD0806"), 0xFFDD0806.toInt())
        val pos = gs("set:badgePos", "tr")
        val bscale = gi("set:badgeSize", 100) / 100f
        val row = listOf("Mail" to 3, "Maps" to 12, "Notes" to 1, "Reader" to 0)
        val tw = dp(44)
        val cellW = w / row.size
        val y = dp(16)
        txt.textSize = dp(11)
        row.forEachIndexed { i, (n, k) ->
            val cx = i * cellW + cellW / 2
            val tx = cx - tw / 2
            tile(c, n, tx, y, tw)
            txt.color = BoardTheme.ink; c.drawText(n, cx, y + tw * 36f / 34f + dp(13), txt)
            val show = k > 0 && !style.equals("none", true)
            if (show) {
                val sz = dp(14) * bscale
                val numeric = style.equals("numeric", true) || (style.equals("dynamic", true) && k > 1)
                val bx = if (pos.startsWith("t")) y - dp(4) else y + tw * 36f / 34f - sz + dp(4)
                val bxx = if (pos.endsWith("l")) tx - dp(4) else tx + tw - sz + dp(4)
                p.style = Paint.Style.FILL; p.color = bc
                c.drawRect(bxx, bx, bxx + sz, bx + sz, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.5f); p.color = Color.BLACK; c.drawRect(bxx, bx, bxx + sz, bx + sz, p)
                if (numeric) { txt.color = Color.WHITE; txt.textSize = sz * 0.7f; c.drawText("$k", bxx + sz / 2, bx + sz * 0.72f, txt); txt.textSize = dp(11) }
            }
        }
    }

    private fun drawNight(c: Canvas, w: Float, h: Float) {
        fun scene(x0: Float, wSc: Float, night: Boolean, cap: String) {
            val bg = if (night) BoardThemes.active.paper[1] else BoardThemes.active.paper[0]
            val ink = if (night) BoardThemes.active.ink[1] else BoardThemes.active.ink[0]
            p.style = Paint.Style.FILL; p.color = bg
            val top = dp(18)
            c.drawRect(x0, top, x0 + wSc, h - dp(8), p)
            p.style = Paint.Style.STROKE; p.strokeWidth = dp(2); p.color = Color.BLACK; c.drawRect(x0, top, x0 + wSc, h - dp(8), p)
            txt.textSize = dp(11); txt.color = BoardTheme.lo; c.drawText(cap, x0 + wSc / 2, dp(13), txt)
            val n2 = listOf("Mail", "Notes", "Maps")
            val tw = dp(30); val cw = wSc / n2.size
            n2.forEachIndexed { i, n ->
                val cx = x0 + i * cw + cw / 2
                tile(c, n, cx - tw / 2, top + dp(10), tw)
                txt.color = ink; txt.textSize = dp(9); c.drawText(n, cx, top + dp(10) + tw + dp(12), txt)
            }
        }
        val gap = dp(12); val wSc = (w - gap) / 2
        scene(0f, wSc, false, "Day")
        scene(wSc + gap, wSc, true, "Night")
    }

    private fun drawHome(c: Canvas, w: Float, h: Float) {
        // wallpaper
        p.style = Paint.Style.FILL; p.color = rgbOf(BoardTheme.wallBase); c.drawRect(0f, 0f, w, h, p)
        p.color = rgbOf(BoardTheme.wallDark); c.drawRect(0f, h * 0.62f, w, h, p)
        val rows = gi("set:gridRows", 5).coerceIn(3, 8)
        val cols = gi("set:gridCols", 4).coerceIn(3, 8)
        val labels = gb("labels", true)
        val top = dp(10); val bottom = dp(26)
        val aw = w - dp(16); val ah = h - top - bottom
        val cw = aw / cols; val ch = ah / rows
        val tw = minOf(cw * 0.6f, ch * 0.62f)
        txt.textSize = dp(7)
        for (r in 0 until rows) for (q in 0 until cols) {
            val cx = dp(8) + q * cw + cw / 2
            val cy = top + r * ch
            tile(c, names[(r * cols + q) % names.size], cx - tw / 2, cy, tw)
            if (labels && ch > tw + dp(10)) { txt.color = Color.WHITE; c.drawText(names[(r * cols + q) % names.size], cx, cy + tw + dp(7), txt) }
        }
        // dim
        if (gb("set:wpDim", false)) { p.color = Color.BLACK; p.alpha = (gi("set:wpDimAmt", 20) * 255 / 100); c.drawRect(0f, 0f, w, h, p); p.alpha = 255 }
        // dock strip
        p.style = Paint.Style.FILL; p.color = BoardTheme.railFill
        val dh = dp(22); c.drawRect(w / 2 - dp(90), h - dh - dp(2), w / 2 + dp(90), h - dp(2), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.5f); p.color = Color.BLACK; c.drawRect(w / 2 - dp(90), h - dh - dp(2), w / 2 + dp(90), h - dp(2), p)
        listOf("Mail", "Maps", "Notes", "Reader").forEachIndexed { i, n -> tile(c, n, w / 2 - dp(84) + i * dp(44), h - dh, dp(16)) }
    }

    private fun drawDock(c: Canvas, w: Float, h: Float) {
        p.style = Paint.Style.FILL; p.color = rgbOf(BoardTheme.wallBase); c.drawRect(0f, 0f, w, h, p)
        val n = gi("set:dockIcons", 5).coerceIn(3, 8)
        val bgOn = gb("set:dockBgOn", true)
        val tw = dp(34); val gap = dp(10)
        val total = n * tw + (n - 1) * gap + dp(16)
        val x0 = w / 2 - total / 2; val y = h / 2 - tw * 0.5f
        if (bgOn) {
            p.color = BoardTheme.railFill; c.drawRect(x0, y - dp(8), x0 + total, y + tw + dp(16), p)
            p.style = Paint.Style.STROKE; p.strokeWidth = dp(2); p.color = Color.BLACK; c.drawRect(x0, y - dp(8), x0 + total, y + tw + dp(16), p)
            p.style = Paint.Style.FILL
        }
        val dockNames = listOf("Mail", "Maps", "Notes", "Reader", "Music", "Clock", "Chat", "Files")
        for (i in 0 until n) tile(c, dockNames[i % dockNames.size], x0 + dp(8) + i * (tw + gap), y, tw)
    }

    private fun drawMotion(c: Canvas, w: Float, h: Float) {
        val still = gb("set:still", false)
        val speed = gs("set:animSpeed", "Normal")
        val dur = when (speed) { "Very slow" -> 1600L; "Slow" -> 1000L; "Fast" -> 350L; "Instant" -> 0L; else -> 600L }
        p.style = Paint.Style.FILL; p.color = BoardTheme.field
        val trackY = h / 2; p.color = BoardTheme.field
        c.drawRect(dp(12), trackY - dp(3), w - dp(12), trackY + dp(3), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(2); p.color = Color.BLACK; c.drawRect(dp(12), trackY - dp(3), w - dp(12), trackY + dp(3), p)
        val boxW = dp(20)
        val frac = if (still || dur == 0L) 0.5f else {
            if (t0 == 0L) t0 = android.os.SystemClock.uptimeMillis()
            val el = (android.os.SystemClock.uptimeMillis() - t0) % (dur * 2)
            val f = el.toFloat() / dur; if (f <= 1f) f else 2f - f
        }
        val bx = dp(12) + frac * (w - dp(24) - boxW)
        p.style = Paint.Style.FILL; p.color = BoardTheme.ink; c.drawRect(bx, trackY - h * 0.25f, bx + boxW, trackY + h * 0.25f, p)
        p.style = Paint.Style.STROKE; p.color = Color.BLACK; p.strokeWidth = dp(2); c.drawRect(bx, trackY - h * 0.25f, bx + boxW, trackY + h * 0.25f, p)
        txt.color = BoardTheme.lo; txt.textSize = dp(10)
        c.drawText(if (still) "Reduce motion is on" else speed, w / 2, h - dp(6), txt)
        if (!still && dur > 0L) postInvalidateOnAnimation()
    }
}

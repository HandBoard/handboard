package com.handboard.launcher.board

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/**
 * Draws the frames, title bars and buttons of the active theme's style kit. Every call returns false (or null) for a
 * theme without a kit, and the caller then draws what it always drew. Main thread only: the paints are shared, so
 * nothing is allocated while drawing.
 */
object BoardKitArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint().apply { style = Paint.Style.STROKE }
    private val rect = RectF()

    private var def: BoardThemes.Def? = null
    private var cached = KitLook.CURRENT

    /** The look of the active theme; looked up again only when the theme changes. */
    fun look(): KitLook {
        val a = BoardThemes.active
        if (a !== def) { def = a; cached = BoardStyleKits.lookOf(BoardStyleKits.forTheme(a.name)) }
        return cached
    }

    private fun shade(color: Int, f: Float) = Color.rgb(
        (Color.red(color) * f).toInt().coerceIn(0, 255), (Color.green(color) * f).toInt().coerceIn(0, 255), (Color.blue(color) * f).toInt().coerceIn(0, 255)
    )

    private fun box(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) { fill.style = Paint.Style.FILL; fill.color = color; c.drawRect(l, t, r, b, fill) }

    /** Two-step bevel, [u] thick per step: light from the top left, or from the bottom right when [sunken]. */
    private fun bevel(c: Canvas, l: Float, t: Float, r: Float, b: Float, u: Float, base: Int, sunken: Boolean) {
        val light = if (BoardTheme.night) shade(base, 1.7f) else Color.WHITE
        val soft = shade(base, 1.12f); val mid = shade(base, 0.62f); val dark = Color.rgb(16, 18, 20)
        val a = if (sunken) mid else light; val a2 = if (sunken) dark else soft
        val z = if (sunken) light else dark; val z2 = if (sunken) soft else mid
        box(c, l, t, r, t + u, a); box(c, l, t, l + u, b, a)
        box(c, l, b - u, r, b, z); box(c, r - u, t, r, b, z)
        box(c, l + u, t + u, r - u, t + 2 * u, a2); box(c, l + u, t + u, l + 2 * u, b - u, a2)
        box(c, l + u, b - 2 * u, r - u, b - u, z2); box(c, r - 2 * u, t + u, r - u, b - u, z2)
    }

    /** Fine horizontal stripes over [l]..[r]. */
    private fun pinstripes(c: Canvas, l: Float, t: Float, r: Float, b: Float, u: Float, color: Int) {
        fill.style = Paint.Style.FILL; fill.color = color
        var y = t; while (y < b) { c.drawRect(l, y, r, minOf(y + u, b), fill); y += 3 * u }
    }

    /** A panel (dock, rail, window face). [u] is one line width in pixels. */
    fun panel(c: Canvas, l: Float, t: Float, r: Float, b: Float, u: Float, color: Int): Boolean {
        when (look()) {
            KitLook.CURRENT -> return false
            KitLook.HARD -> {
                box(c, l + 3 * u, t + 3 * u, r + 3 * u, b + 3 * u, Color.BLACK)
                box(c, l, t, r, b, BoardTheme.ink)
                box(c, l + u, t + u, r - u, b - u, color)
                line.color = BoardTheme.ink; line.strokeWidth = u
                c.drawRect(l + 2.5f * u, t + 2.5f * u, r - 2.5f * u, b - 2.5f * u, line)
            }
            KitLook.RAISED -> { box(c, l, t, r, b, color); bevel(c, l, t, r, b, u, color, false) }
            KitLook.GLOSS -> {
                val rad = 8 * u
                fill.style = Paint.Style.FILL; fill.color = 0x38000000
                rect.set(l, t + 2 * u, r, b + 3 * u); c.drawRoundRect(rect, rad, rad, fill)
                fill.color = color; rect.set(l, t, r, b); c.drawRoundRect(rect, rad, rad, fill)
                pinstripes(c, l + 2 * u, t + rad, r - 2 * u, b - rad, u, if (BoardTheme.night) 0x12FFFFFF else 0x10203050)
                fill.color = if (BoardTheme.night) 0x1CFFFFFF else 0x90FFFFFF.toInt()
                rect.set(l + 2 * u, t + 2 * u, r - 2 * u, t + (b - t) * 0.42f); c.drawRoundRect(rect, rad * .7f, rad * .7f, fill)
                line.color = if (BoardTheme.night) 0x60FFFFFF else 0x70405060; line.strokeWidth = u
                rect.set(l + u / 2, t + u / 2, r - u / 2, b - u / 2); c.drawRoundRect(rect, rad, rad, line)
            }
            KitLook.GLASS -> {
                val dock = color == BoardTheme.railFill                       // the dock lets the wallpaper through
                fill.style = Paint.Style.FILL; fill.color = 0x50000000; rect.set(l, t + 2 * u, r, b + 3 * u); c.drawRoundRect(rect, 12 * u, 12 * u, fill)
                glass(c, l, t, r, b, u, if (dock) (color and 0xFFFFFF) or (0xA8 shl 24) else color, 12 * u, if (dock) (b - t) * .5f else minOf((b - t) * .5f, 26 * u))
            }
        }
        return true
    }

    /** Dark glass: a rounded body, a lighter upper half and a bright edge. */
    private fun glass(c: Canvas, l: Float, t: Float, r: Float, b: Float, u: Float, color: Int, rad: Float, shine: Float) {
        fill.style = Paint.Style.FILL; fill.color = color
        rect.set(l, t, r, b); c.drawRoundRect(rect, rad, rad, fill)
        fill.color = 0x24FFFFFF; rect.set(l + u, t + u, r - u, t + shine); c.drawRoundRect(rect, rad * .8f, rad * .8f, fill)
        line.color = 0x66FFFFFF; line.strokeWidth = u
        rect.set(l + u / 2, t + u / 2, r - u / 2, b - u / 2); c.drawRoundRect(rect, rad, rad, line)
    }

    /** A window title bar with its close box; [close] receives where the box is drawn. */
    fun titleBar(c: Canvas, w: Float, h: Float, d: Float, title: String, tp: Paint, close: RectF): Boolean {
        val u = maxOf(1f, d); val s = 14 * d; val cy = (h - s) / 2; val base = h / 2 + 4 * d
        when (look()) {
            KitLook.CURRENT -> return false
            KitLook.HARD -> {
                val paper = BoardTheme.paper; val ink = BoardTheme.ink
                box(c, 0f, 0f, w, h, ink); box(c, 2 * u, 2 * u, w - 2 * u, h - 2 * u, paper)
                pinstripes(c, 5 * u, 5 * u, w - 5 * u, h - 5 * u, u, ink)
                close.set(12 * d, cy, 12 * d + s, cy + s)
                box(c, close.left - 4 * u, 2 * u, close.right + 4 * u, h - 2 * u, paper)
                box(c, close.left, close.top, close.right, close.bottom, ink); box(c, close.left + u, close.top + u, close.right - u, close.bottom - u, paper)
                tp.color = ink; val tw = tp.measureText(title)
                box(c, w / 2 - tw / 2 - 8 * d, 2 * u, w / 2 + tw / 2 + 8 * d, h - 2 * u, paper)
                c.drawText(title, w / 2, base, tp)
            }
            KitLook.RAISED -> {
                box(c, 0f, 0f, w, h, BoardTheme.case)
                bevelTop(c, w, h, u)
                box(c, 3 * u, 3 * u, w - 3 * u, h - u, TITLE); box(c, 3 * u, 3 * u, w * .45f, h - u, TITLE_LEFT)
                close.set(w - 6 * u - s, cy + u, w - 6 * u, cy + u + s)
                box(c, close.left, close.top, close.right, close.bottom, BoardTheme.case); bevel(c, close.left, close.top, close.right, close.bottom, u * .75f, BoardTheme.case, false)
                line.color = BoardTheme.ink; line.strokeWidth = 1.5f * u; val m = s * .32f
                c.drawLine(close.left + m, close.top + m, close.right - m, close.bottom - m, line); c.drawLine(close.right - m, close.top + m, close.left + m, close.bottom - m, line)
                tp.color = Color.WHITE; c.drawText(title, minOf(w / 2, 10 * d + tp.measureText(title) / 2), base + u, tp)
            }
            KitLook.GLOSS -> {
                val case = BoardTheme.case
                box(c, 0f, 0f, w, h, case); pinstripes(c, 0f, 0f, w, h, u, if (BoardTheme.night) 0x12FFFFFF else 0x14203050)
                box(c, 0f, 0f, w, h * .48f, if (BoardTheme.night) 0x1CFFFFFF else 0x90FFFFFF.toInt())
                box(c, 0f, h - u, w, h, if (BoardTheme.night) 0x60FFFFFF else 0x70405060)
                close.set(10 * d, cy, 10 * d + s, cy + s); val r = s / 2
                fill.color = 0xFFD9483B.toInt(); c.drawCircle(close.centerX(), close.centerY(), r, fill)
                fill.color = 0x80FFFFFF.toInt(); rect.set(close.left + s * .22f, close.top + s * .08f, close.right - s * .22f, close.top + s * .48f); c.drawOval(rect, fill)
                tp.color = BoardTheme.ink; c.drawText(title, w / 2, base, tp)
            }
            KitLook.GLASS -> {
                box(c, 0f, 0f, w, h, BoardTheme.case); box(c, 0f, 0f, w, h * .5f, 0x30FFFFFF); box(c, 0f, h - u, w, h, 0x66FFFFFF)
                close.set(10 * d, cy, 10 * d + s, cy + s); val m = s * .32f
                fill.color = 0x40FFFFFF; c.drawCircle(close.centerX(), close.centerY(), s / 2, fill)
                line.color = BoardTheme.ink; line.strokeWidth = 1.5f * u
                c.drawLine(close.left + m, close.top + m, close.right - m, close.bottom - m, line); c.drawLine(close.right - m, close.top + m, close.left + m, close.bottom - m, line)
                tp.color = BoardTheme.ink; c.drawText(title, w / 2, base, tp)
            }
        }
        return true
    }

    private fun bevelTop(c: Canvas, w: Float, h: Float, u: Float) {
        val light = if (BoardTheme.night) shade(BoardTheme.case, 1.7f) else Color.WHITE
        box(c, 0f, 0f, w, u, light); box(c, 0f, 0f, u, h, light); box(c, w - u, 0f, w, h, Color.rgb(16, 18, 20))
    }

    /** Window background with the usual [room] (dp) at the right and bottom, or null for a theme without a kit. */
    fun window(d: Float, color: Int = BoardTheme.paper, room: Float = 3f): Drawable? =
        if (look() == KitLook.CURRENT) null else Art { c, w, h -> panel(c, 0f, 0f, w - room * d, h - room * d, maxOf(1f, d), color) }

    /** Button background (a [strong] button is the main choice), or null for a theme without a kit. */
    fun button(d: Float, strong: Boolean): Drawable? {
        val u = maxOf(1f, d)
        return when (look()) {
            KitLook.CURRENT -> null
            KitLook.HARD -> Art { c, w, h -> box(c, 0f, 0f, w, h, BoardTheme.ink); val e = if (strong) 3 * u else u; box(c, e, e, w - e, h - e, BoardTheme.paper) }
            KitLook.RAISED -> Art { c, w, h ->
                val o = if (strong) u else 0f
                if (strong) box(c, 0f, 0f, w, h, Color.rgb(16, 18, 20))
                box(c, o, o, w - o, h - o, BoardTheme.case); bevel(c, o, o, w - o, h - o, u, BoardTheme.case, false)
            }
            KitLook.GLASS -> Art { c, w, h -> glass(c, 0f, 0f, w, h, u, if (strong) GLOSS_MAIN else BoardTheme.case, 9 * u, h * .5f) }
            KitLook.GLOSS -> Art { c, w, h ->
                val r = h / 2
                fill.style = Paint.Style.FILL; fill.color = if (strong) GLOSS_MAIN else BoardTheme.case
                rect.set(0f, 0f, w, h); c.drawRoundRect(rect, r, r, fill)
                fill.color = if (strong) 0x30FFFFFF else if (BoardTheme.night) 0x1CFFFFFF else 0x90FFFFFF.toInt()
                rect.set(2 * u, 2 * u, w - 2 * u, h * .48f); c.drawRoundRect(rect, r, r, fill)
                line.color = if (BoardTheme.night) 0x60FFFFFF else 0x70405060; line.strokeWidth = u
                rect.set(u / 2, u / 2, w - u / 2, h - u / 2); c.drawRoundRect(rect, r, r, line)
            }
        }
    }

    /** Text colour that is readable on [button], or null for a theme without a kit. */
    fun buttonInk(strong: Boolean): Int? = when (look()) {
        KitLook.CURRENT -> null
        KitLook.GLOSS, KitLook.GLASS -> if (strong) Color.WHITE else BoardTheme.ink
        else -> BoardTheme.ink
    }

    private const val HARD_CONTRAST = 14f
    private fun oneBit(sign: Float): ColorMatrixColorFilter {
        val k = HARD_CONTRAST * sign; val o = 127.5f - k * 127.5f
        val r = .299f * k; val g = .587f * k; val b = .114f * k
        return ColorMatrixColorFilter(floatArrayOf(r, g, b, 0f, o, r, g, b, 0f, o, r, g, b, 0f, o, 0f, 0f, 0f, 1f, 0f))
    }
    private val dayTile = oneBit(1f)

    /** Colour treatment of an app tile: black and white for a one-bit kit, or null to keep the tile's colours. */
    fun tileFilter(): ColorFilter? = if (look() == KitLook.HARD) dayTile else null

    /** The shine over a tile of a glossy kit: light above the middle, a soft glow at the bottom. */
    fun tileShine(c: Canvas, l: Float, t: Float, w: Float, h: Float) {
        if (look() == KitLook.GLASS) {                          // one curved reflection over the upper half, inside the tile
            val k = w * .06f
            c.save(); c.clipRect(l + k, t + k, l + w - k, t + h - k)
            fill.style = Paint.Style.FILL; fill.color = 0x5CFFFFFF
            rect.set(l - w * .35f, t - h * .62f, l + w * 1.35f, t + h * .5f); c.drawOval(rect, fill)
            c.restore(); return
        }
        if (look() != KitLook.GLOSS) return
        val e = w * .07f; val r = w * .16f
        fill.style = Paint.Style.FILL; fill.color = 0x73FFFFFF
        rect.set(l + e, t + e, l + w - e, t + h * .47f); c.drawRoundRect(rect, r, r, fill)
        fill.color = 0x22FFFFFF; rect.set(l + e * 2, t + h * .72f, l + w - e * 2, t + h - e); c.drawOval(rect, fill)
    }

    /** Home label text and its outline on a dark kit wallpaper: white on near black; null keeps the theme's own colours. */
    fun homeInk(): Int? = if (look() != KitLook.CURRENT && darkWall()) Color.WHITE else null
    fun homeHalo(): Int? = if (look() != KitLook.CURRENT && darkWall()) 0xFF0A1416.toInt() else null
    private fun darkWall(): Boolean { val w = BoardTheme.wallBase; return w[0] * 299 + w[1] * 587 + w[2] * 114 < 128000 }

    /** Title bar and main button colours; white text on each is at least 4.5:1 (BoardStyleKitTest). */
    const val TITLE = 0xFF2C5C8A.toInt()
    const val TITLE_LEFT = 0xFF1B3A66.toInt()
    const val GLOSS_MAIN = 0xFF1F62B0.toInt()

    private class Art(val paint: (Canvas, Float, Float) -> Unit) : Drawable() {
        override fun draw(canvas: Canvas) {
            val b = bounds; canvas.save(); canvas.translate(b.left.toFloat(), b.top.toFloat()); paint(canvas, b.width().toFloat(), b.height().toFloat()); canvas.restore()
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}

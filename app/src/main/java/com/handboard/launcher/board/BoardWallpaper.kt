package com.handboard.launcher.board

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Default Board wallpaper: an ordered-dither (Bayer 4x4) vertical gradient across three teal tones
 * from [BoardTheme] — dark at the top, base in the middle, light at the bottom. Cached per size + mode.
 */
object BoardWallpaper {
    private val BAYER = arrayOf(
        intArrayOf(0, 8, 2, 10), intArrayOf(12, 4, 14, 6),
        intArrayOf(3, 11, 1, 9), intArrayOf(15, 7, 13, 5)
    )

    private var cached: Bitmap? = null
    private var cw = 0; private var ch = 0; private var cNight = false

    fun invalidate() { cached?.recycle(); cached = null; cw = 0; ch = 0 }

    fun bitmap(w: Int, h: Int): Bitmap {
        BoardKitWallpaper.bitmap(w, h)?.let { return it }
        cached?.let { if (cw == w && ch == h && cNight == BoardTheme.night) return it }
        val dark = BoardTheme.wallDark; val base = BoardTheme.wallBase; val light = BoardTheme.wallLight
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val px = IntArray(w * h)
        for (y in 0 until h) {
            // bias the gradient down a touch so the dark band clears the status bar
            val g = (if (h > 1) y.toFloat() / (h - 1) else 0f).let { (it - 0.06f).coerceIn(0f, 1f) }
            val a: IntArray; val b: IntArray; val f: Float
            if (g < 0.5f) { a = dark; b = base; f = g / 0.5f } else { a = base; b = light; f = (g - 0.5f) / 0.5f }
            for (x in 0 until w) {
                val thr = (BAYER[y and 3][x and 3] + 0.5f) / 16f
                val c = if (f > thr) b else a
                px[y * w + x] = Color.rgb(c[0], c[1], c[2])
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        cached?.recycle(); cached = bmp; cw = w; ch = h; cNight = BoardTheme.night
        return bmp
    }
}

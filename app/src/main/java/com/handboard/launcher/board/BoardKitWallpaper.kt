package com.handboard.launcher.board

import android.graphics.Bitmap

/** The style kit's checker wallpaper: built once per size and palette, then reused. Drawing never builds it. */
object BoardKitWallpaper {
    /** Side of one checker cell and width of one stripe in px. */
    const val CELL_PX = 2

    private var on = false
    private var stripes = false
    private var paper = 0
    private var shade = 0
    private var cached: Bitmap? = null

    /** Chooses the kit wallpaper for this mode. Main thread. Call prepare() after it. */
    fun select(kit: BoardStyleKit, night: Boolean, ownChoice: Boolean) {
        val palette = kit.palette(night)
        val treated = BoardKitSource.wallpaperTreated(kit, night)
        on = BoardKitSource.pick(ownChoice, "", treated) == KitSource.KIT &&
            kit.wallpaper != KitWallpaper.CURRENT
        stripes = kit.wallpaper == KitWallpaper.STRIPES
        if (palette != null) {
            paper = palette.paper
            shade = palette.shade
        }
        cached = null
    }

    /** Builds the checker for a size if needed. Main thread, on size change and after select(). */
    fun prepare(w: Int, h: Int) {
        if (!on || w <= 0 || h <= 0) {
            cached = null
            return
        }
        val c = cached
        if (c != null && c.width == w && c.height == h) return
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val row = IntArray(w)
        for (y in 0 until h) {
            for (x in 0 until w) row[x] = if (stripes) BoardKitSource.stripeAt(x, CELL_PX, paper, shade) else BoardKitSource.checkerAt(x, y, CELL_PX, paper, shade)
            b.setPixels(row, 0, w, 0, y, w, 1)
        }
        cached = b
    }

    /** The prepared kit wallpaper, or null when the own wallpaper or the theme's art applies. Allocation free. */
    fun bitmap(w: Int, h: Int): Bitmap? {
        val c = cached ?: return null
        return if (on && c.width == w && c.height == h) c else null
    }
}

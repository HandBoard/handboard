package com.handboard.launcher.board

/** Which source draws one part of the home: own choice, icon pack, style kit, or the theme's own art. */
enum class KitSource { OWN, PACK, KIT, THEME }

/** Pure rules for the style kit's wallpaper and icon treatment. No Android imports. */
object BoardKitSource {
    /** 4x4 ordered-dither threshold matrix, values 0..15. */
    private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

    /** True when the kit draws the wallpaper in this mode. */
    fun wallpaperTreated(kit: BoardStyleKit, night: Boolean): Boolean =
        kit.wallpaper != KitWallpaper.CURRENT && kit.palette(night) != null

    /** True when the kit draws the app icons in this mode. */
    fun iconTreated(kit: BoardStyleKit, night: Boolean): Boolean =
        kit.icon != KitIcon.CURRENT && kit.palette(night) != null

    /** Order: own choice, then icon pack (empty means none), then kit, then theme tile. */
    fun pick(ownChoice: Boolean, pack: String, treated: Boolean): KitSource = when {
        ownChoice -> KitSource.OWN
        pack.isNotEmpty() -> KitSource.PACK
        treated -> KitSource.KIT
        else -> KitSource.THEME
    }

    /** Brightness 0..255 of an ARGB colour, integer maths. */
    fun luma(argb: Int): Int =
        (((argb shr 16) and 0xFF) * 299 + ((argb shr 8) and 0xFF) * 587 + (argb and 0xFF) * 114) / 1000

    /** Ordered dither of a luma grid into two colours only: ink when dark, paper when light. */
    fun oneBit(luma: IntArray, width: Int, height: Int, ink: Int, paper: Int): IntArray {
        val out = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val threshold = BAYER[(y and 3) * 4 + (x and 3)] * 16 + 8
                val v = luma[y * width + x].coerceIn(0, 255)
                out[y * width + x] = if (v > threshold) paper else ink
            }
        }
        return out
    }

    /** Fine vertical stripes: one line of shade, then two of paper. */
    fun stripeAt(x: Int, line: Int, paper: Int, shade: Int): Int = if (line > 0 && (x / line) % 3 == 0) shade else paper

    /** Checker colour at x, y: paper or shade, alternating every cell pixels. */
    fun checkerAt(x: Int, y: Int, cell: Int, paper: Int, shade: Int): Int {
        if (cell <= 0) return paper
        return if ((((x / cell) + (y / cell)) and 1) == 0) paper else shade
    }
}

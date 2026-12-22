package com.handboard.launcher.board

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable

/** Kit icons: each app icon is treated once, off the main thread, and cached. Drawing only reads the map. */
object BoardKitIcons {
    /** Side of a treated icon in px. */
    const val ICON_PX = 96

    @Volatile private var icons: Map<String, Bitmap> = emptyMap()

    /** Counts publishes; a tile cache compares it to know when to redraw. */
    @Volatile var generation = 0
        private set

    /** Treated icon for an app package, or null for the theme tile. Allocation free. */
    fun iconFor(pkg: String): Bitmap? = icons[pkg]

    /** Swaps in a new map (main thread). */
    fun publish(map: Map<String, Bitmap>) {
        icons = map
        generation++
    }

    /** Builds treated icons for the packages. Call off the main thread; empty when the kit has no icon treatment. */
    fun build(context: Context, pkgs: Collection<String>, kit: BoardStyleKit, night: Boolean): Map<String, Bitmap> {
        if (kit.icon != KitIcon.DITHER_1BIT) return emptyMap()
        val palette = kit.palette(night) ?: return emptyMap()
        val pm = context.packageManager
        val out = HashMap<String, Bitmap>()
        for (pkg in pkgs) {
            val d: Drawable = try {
                pm.getApplicationIcon(pkg)
            } catch (e: Exception) {
                continue
            }
            out[pkg] = treat(d, palette.ink, palette.paper)
        }
        return out
    }

    private fun treat(d: Drawable, ink: Int, paper: Int): Bitmap {
        val src = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, ICON_PX, ICON_PX)
        d.draw(Canvas(src))
        val pixels = IntArray(ICON_PX * ICON_PX)
        src.getPixels(pixels, 0, ICON_PX, 0, 0, ICON_PX, ICON_PX)
        val luma = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            luma[i] = if ((p ushr 24) == 0) 255 else BoardKitSource.luma(p)
        }
        val bits = BoardKitSource.oneBit(luma, ICON_PX, ICON_PX, ink, paper)
        val out = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        out.setPixels(bits, 0, ICON_PX, 0, 0, ICON_PX, ICON_PX)
        src.recycle()
        return out
    }
}

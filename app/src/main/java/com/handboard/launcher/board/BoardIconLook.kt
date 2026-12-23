package com.handboard.launcher.board

import kotlin.math.ceil
import kotlin.math.roundToInt

/** How app tiles are drawn: Icon pack, Themed icons, Normalise legacy icons, Legacy icon background (Look and feel, Icon style). Pure; no Android imports. */
object BoardIconLook {
    const val PACK_KEY = "set:icPack"
    const val THEMED_KEY = "set:icTheme"
    const val NORM_KEY = "set:icNorm"
    const val BG_KEY = "set:icBg"
    /** Row default of "Legacy icon background". */
    const val TODAY_BG = 0xFFFFFFFF.toInt()
    /** Share of the tile left empty on each side of a normalised legacy icon. */
    const val NORM_INSET = 0.125f
    const val MIN_PX = 96
    const val STEP_PX = 32
    const val LUMA_R = 0.299f
    const val LUMA_G = 0.587f
    const val LUMA_B = 0.114f

    enum class Source(val label: String) { BOARD_PIXEL("Board pixel"), APP_ICONS("App icons"), ADAPTIVE_ONLY("Adaptive icons only") }

    /** Parsed look; the defaults are today's tiles. */
    data class Look(val source: Source = Source.BOARD_PIXEL, val themed: Boolean = false, val normalise: Boolean = true, val background: Int = TODAY_BG)

    /** Choices of "Icon pack", in row order. */
    fun sources(): List<Pair<String, String>> = Source.values().map { it.label to it.label }

    /** Source ignoring case and spaces; missing, unknown or non-text gives BOARD_PIXEL. */
    fun source(saved: Any?): Source {
        val s = (saved as? String)?.trim() ?: return Source.BOARD_PIXEL
        return Source.values().firstOrNull { it.label.equals(s, ignoreCase = true) } ?: Source.BOARD_PIXEL
    }

    /** A Boolean, or the text "true"/"false"; anything else gives fallback. */
    fun flag(saved: Any?, fallback: Boolean): Boolean = when (saved) {
        is Boolean -> saved
        is String -> when (saved.trim().lowercase()) { "true" -> true; "false" -> false; else -> fallback }
        else -> fallback
    }

    /** ARGB of "#RRGGBB" or "#AARRGGBB" (or an Int); anything else gives TODAY_BG. */
    fun background(saved: Any?): Int {
        if (saved is Number) return saved.toInt()
        val s = (saved as? String)?.trim()?.removePrefix("#") ?: return TODAY_BG
        if (s.length != 6 && s.length != 8) return TODAY_BG
        if (!s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return TODAY_BG
        val v = s.toLong(16)
        return if (s.length == 6) (v or 0xFF000000L).toInt() else v.toInt()
    }

    /** All four saved values of the prefs map to one look. */
    fun look(all: Map<String, *>): Look =
        Look(source(all[PACK_KEY]), flag(all[THEMED_KEY], false), flag(all[NORM_KEY], true), background(all[BG_KEY]))

    fun isDefault(look: Look): Boolean = look == Look()

    /** True when every tile is drawn exactly as today (normalise and background only matter for own icons). */
    fun drawsToday(look: Look): Boolean = look.source == Source.BOARD_PIXEL && !look.themed

    /** True when this app shows its own icon instead of the pixel tile. */
    fun drawsReal(look: Look, adaptive: Boolean): Boolean = when (look.source) {
        Source.BOARD_PIXEL -> false
        Source.APP_ICONS -> true
        Source.ADAPTIVE_ONLY -> adaptive
    }

    /** True when an own legacy icon is shrunk onto the background fill. */
    fun framesLegacy(look: Look, adaptive: Boolean): Boolean = !adaptive && look.normalise && drawsReal(look, adaptive)

    /** Empty room on each side of a normalised legacy icon, in px. */
    fun inset(sizePx: Float): Float = sizePx * NORM_INSET

    /** Bitmap size for a tile: at least MIN_PX, rounded up to a multiple of STEP_PX. */
    fun bitmapPx(tilePx: Float): Int = maxOf(MIN_PX, ceil(tilePx / STEP_PX).toInt() * STEP_PX)

    /** 4x5 colour matrix: dark pixels become ink, light pixels become paper; alpha is kept. */
    fun duotone(ink: Int, paper: Int): FloatArray {
        val m = FloatArray(20)
        for (row in 0..2) {
            val shift = 16 - row * 8
            val i = ((ink shr shift) and 0xFF).toFloat()
            val p = ((paper shr shift) and 0xFF).toFloat()
            val d = (p - i) / 255f
            m[row * 5] = d * LUMA_R * 255f / 255f * 1f
            m[row * 5 + 1] = d * LUMA_G
            m[row * 5 + 2] = d * LUMA_B
            m[row * 5 + 4] = i
        }
        m[18] = 1f
        return m
    }

    /** What duotone(ink, paper) makes of one pixel. */
    fun tone(argb: Int, ink: Int, paper: Int): Int {
        val m = duotone(ink, paper)
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        val a = argb ushr 24
        fun ch(row: Int): Int =
            (m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 3] * a + m[row * 5 + 4]).roundToInt().coerceIn(0, 255)
        return (ch(3) shl 24) or (ch(0) shl 16) or (ch(1) shl 8) or ch(2)
    }
}

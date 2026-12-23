package com.handboard.launcher.board

/** Look and feel: Accent colour, Font, Text size. Pure; no Android imports. */
object BoardLookFeel {
    const val ACCENT_KEY = "set:accent"
    const val FONT_KEY = "set:fontFamily"
    const val SCALE_KEY = "set:fontScale"
    /** Row default of "Accent colour"; it means today's title colour. */
    const val TODAY_ACCENT = 0xFF0000D4.toInt()
    /** Row default of "Font"; it means today's label font. */
    const val TODAY_FONT = "pixel"
    const val MIN_SCALE = 80
    const val MAX_SCALE = 150
    const val MIN_CONTRAST = 4.5
    /** Line height as a share of the text size. */
    const val LINE = 1.2f
    private val FONTS = listOf("System", "pixel", "Condensed", "Medium", "Light", "Black")

    /** Parsed look; the defaults are today's look. accent/font null = today's. */
    data class Look(val accent: Int? = null, val font: String? = null, val scale: Float = 1f)

    /** The look in use; set by load(), read by the home, dock, drawer and folders. */
    @Volatile var now: Look = Look()

    fun load(all: Map<String, *>) { now = look(all) }

    /** Choices of "Font", in row order (the same list as the row has today). */
    fun fonts(): List<Pair<String, String>> = FONTS.map { it to it }

    /** Opaque ARGB of "#RRGGBB" or "#AARRGGBB"; null for missing, invalid, non-text or the row default. */
    fun accent(saved: Any?): Int? {
        val s = (saved as? String)?.trim()?.removePrefix("#") ?: return null
        if (s.length != 6 && s.length != 8) return null
        if (!s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val c = (s.toLong(16) or 0xFF000000L).toInt()
        return if (c == TODAY_ACCENT) null else c
    }

    /** Font name ignoring case; null for missing, unknown, non-text or today's "pixel". */
    fun font(saved: Any?): String? {
        val s = (saved as? String)?.trim() ?: return null
        val f = FONTS.firstOrNull { it.equals(s, ignoreCase = true) } ?: return null
        return if (f == TODAY_FONT) null else f
    }

    /** Text scale from a Number or numeric String in MIN_SCALE..MAX_SCALE percent; anything else gives 1f. */
    fun scale(saved: Any?): Float {
        val n = when (saved) { is Number -> saved.toInt(); is String -> saved.trim().toIntOrNull(); else -> null }
        return if (n != null && n in MIN_SCALE..MAX_SCALE) n / 100f else 1f
    }

    fun look(all: Map<String, *>): Look = Look(accent(all[ACCENT_KEY]), font(all[FONT_KEY]), scale(all[SCALE_KEY]))

    fun isDefault(look: Look): Boolean = look == Look()

    /** Font for labels: their own row's choice wins, else the Look and feel font; null = today's. */
    fun fontFor(own: String?, look: Look): String? = own ?: look.font

    /** Largest text size whose lines fit in a band of this height. */
    fun room(band: Float, lines: Int): Float = band / (lines.coerceAtLeast(1) * LINE)

    /** Label size: base at 1f exactly; smaller below; above, grows up to room but never below base. */
    fun textSize(base: Float, scale: Float, room: Float): Float = when {
        scale == 1f -> base
        scale < 1f -> base * scale
        else -> maxOf(base, minOf(base * scale, room))
    }

    /** Opaque blend of a toward b by t (0 = a, 1 = b). */
    fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int): Int = (((a shr s) and 0xFF) * (1f - t) + ((b shr s) and 0xFF) * t + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Title colour: today's without an accent; else the accent, blended toward today's in tenths until it reaches MIN_CONTRAST on behind. */
    fun title(today: Int, accent: Int?, behind: Int, ratio: (Int, Int) -> Double): Int {
        if (accent == null) return today
        for (step in 0..10) {
            val c = mix(accent, today, step / 10f)
            if (ratio(c, behind) >= MIN_CONTRAST) return c
        }
        return today
    }
}

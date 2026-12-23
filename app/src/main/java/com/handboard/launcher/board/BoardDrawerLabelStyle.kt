package com.handboard.launcher.board

/** Look of app names in the app drawer (Settings, App drawer, Icon layout, Labels). Pure; no Android imports. */
object BoardDrawerLabelStyle {
    /** Saved key of "Label size". */
    const val SIZE_KEY = "set:drLabelSize"
    /** Saved key of "Label lines". */
    const val LINES_KEY = "set:drLabelLines"
    /** Saved key of "Label colour". */
    const val COLOR_KEY = "set:drLabelColor"
    /** Saved key of "Label background". */
    const val BG_KEY = "set:drLabelBg"
    /** Row default of "Label lines"; it and anything out of range mean today's wrapping. */
    const val DEFAULT_LINES = 2
    /** Text size factor for "Small". */
    const val SMALL_SCALE = 0.85f
    /** Text size factor for "Large". */
    const val LARGE_SCALE = 1.15f
    private const val BLACK = 0xFF000000.toInt()

    /** Shape behind a label. */
    enum class Background(val label: String) { NONE("None"), PILL("Pill"), BOX("Box") }

    /** Parsed look; lines null and color null mean today's value. */
    data class Look(val scale: Float = 1f, val lines: Int? = null, val color: Int? = null, val background: Background = Background.NONE)

    /** Choices of "Label size", in row order. */
    fun sizes(): List<Pair<String, String>> = listOf("Small" to "Small", "Medium" to "Medium", "Large" to "Large")

    /** Choices of "Label background", in row order. */
    fun backgrounds(): List<Pair<String, String>> = Background.values().map { it.label to it.label }

    /** Text size factor; null, Medium or unknown give 1. */
    fun scale(saved: String?): Float = when (saved?.trim()?.lowercase()) {
        "small" -> SMALL_SCALE
        "large" -> LARGE_SCALE
        else -> 1f
    }

    /** Lines to draw; only a saved value below DEFAULT_LINES (and at least 1) changes today's count. */
    fun lines(saved: Int?, today: Int): Int = if (saved != null && saved >= 1 && saved < DEFAULT_LINES) saved else today

    /** ARGB of "#RRGGBB" or "#AARRGGBB"; null for missing, invalid or opaque black (the row default = theme ink). */
    fun color(saved: String?): Int? {
        val s = saved?.trim() ?: return null
        if (!s.startsWith("#")) return null
        val hex = s.substring(1)
        if (hex.isEmpty() || !hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        val v = hex.toLong(16)
        val argb = when (hex.length) { 6 -> (0xFF000000L or v).toInt(); 8 -> v.toInt(); else -> return null }
        return if (argb == BLACK) null else argb
    }

    /** Background choice, ignoring case and spaces; unknown gives NONE. */
    fun background(saved: String?): Background =
        Background.values().firstOrNull { it.label.equals(saved?.trim(), ignoreCase = true) } ?: Background.NONE

    /** All four saved values to one look. */
    fun look(size: String?, lines: Int?, colour: String?, bg: String?): Look =
        Look(scale(size), lines?.takeIf { it >= 1 && it < DEFAULT_LINES }, color(colour), background(bg))

    /** True when the look draws exactly today's labels. */
    fun isDefault(look: Look): Boolean = look == Look()

    /** Corner radius of the label background for a background of this height. */
    fun radius(background: Background, height: Float): Float = if (background == Background.PILL) height / 2f else 0f

    /** Text colour: the chosen colour, else today's ink, else onFill when a background is drawn. */
    fun ink(color: Int?, background: Background, today: Int, onFill: Int): Int =
        color ?: if (background == Background.NONE) today else onFill
}

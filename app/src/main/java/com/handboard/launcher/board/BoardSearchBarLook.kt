package com.handboard.launcher.board

/** Look of the search bar: Shape, Colour, Transparency (Settings, Home screen, Search bar style). Pure; no Android imports. */
object BoardSearchBarLook {
    /** Saved key of "Shape". */
    const val SHAPE_KEY = "set:sbStyle"
    /** Saved key of "Colour". */
    const val COLOR_KEY = "set:sbColor"
    /** Saved key of "Transparency". */
    const val ALPHA_KEY = "set:sbAlpha"
    /** Row default of "Colour"; it means today's field fill. */
    const val TODAY_COLOR = 0xFFFFFFFF.toInt()
    /** Highest transparency in percent. */
    const val MAX_TRANSPARENCY = 100
    /** Corner radius of "Rounded" in dp. */
    const val ROUNDED_DP = 8f
    private const val BLACK = 0xFF000000.toInt()

    /** Shapes of the box, in row order. */
    enum class Shape(val label: String) { ROUNDED("Rounded"), SQUARE("Square"), PILL("Pill"), PIXEL_BOX("Pixel box") }

    /** Parsed look; the defaults are today's box. color null = today's field fill. */
    data class Look(val shape: Shape = Shape.PIXEL_BOX, val color: Int? = null, val transparency: Int = 0)

    /** Choices of "Shape", in row order. */
    fun shapes(): List<Pair<String, String>> = Shape.values().map { it.label to it.label }

    /** Shape ignoring case and spaces; missing, unknown or non-text gives PIXEL_BOX. */
    fun shape(saved: Any?): Shape {
        val s = (saved as? String)?.trim() ?: return Shape.PIXEL_BOX
        return Shape.values().firstOrNull { it.label.equals(s, ignoreCase = true) } ?: Shape.PIXEL_BOX
    }

    /** ARGB of "#RRGGBB" or "#AARRGGBB"; null for missing, invalid, non-text or the row default white. Black is kept. */
    fun color(saved: Any?): Int? {
        val s = (saved as? String)?.trim() ?: return null
        val c = BoardDrawerLabelStyle.color(s)
            ?: if (s.equals("#000000", ignoreCase = true) || s.equals("#FF000000", ignoreCase = true)) BLACK else return null
        return if (c == TODAY_COLOR) null else c
    }

    /** Percent from a Number or numeric String in 0..MAX_TRANSPARENCY; anything else gives 0. */
    fun transparency(saved: Any?): Int {
        val n = when (saved) { is Number -> saved.toInt(); is String -> saved.trim().toIntOrNull(); else -> null }
        return if (n != null && n in 0..MAX_TRANSPARENCY) n else 0
    }

    /** All three saved values of the prefs map to one look. */
    fun look(all: Map<String, *>): Look = Look(shape(all[SHAPE_KEY]), color(all[COLOR_KEY]), transparency(all[ALPHA_KEY]))

    /** True when the look draws exactly today's box. */
    fun isDefault(look: Look): Boolean = look == Look()

    /** True when the text keeps today's colour (no colour and no transparency chosen). */
    fun keepsTodayInk(look: Look): Boolean = look.color == null && look.transparency == 0

    /** Fill alpha 0..255 for a transparency percent; 0 % = 255. */
    fun alpha(transparency: Int): Int = 255 - transparency.coerceIn(0, MAX_TRANSPARENCY) * 255 / MAX_TRANSPARENCY

    /** Fill ARGB: the chosen colour or today's, with its alpha scaled by the transparency. */
    fun fill(look: Look, today: Int): Int {
        val base = look.color ?: today
        val a = (base ushr 24) * alpha(look.transparency) / 255
        return (a shl 24) or (base and 0x00FFFFFF)
    }

    /** Opaque colour of fill drawn over under. */
    fun over(fill: Int, under: Int): Int {
        val a = fill ushr 24
        fun mix(shift: Int): Int = (((fill shr shift) and 0xFF) * a + ((under shr shift) and 0xFF) * (255 - a) + 127) / 255
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** Corner radius in px for a box of this height. */
    fun radius(shape: Shape, height: Float, density: Float): Float = when (shape) {
        Shape.ROUNDED -> ROUNDED_DP * density
        Shape.PILL -> height / 2f
        else -> 0f
    }

    /** Outline width in px: 2dp for Pixel box, else 1dp. */
    fun stroke(shape: Shape, density: Float): Float = if (shape == Shape.PIXEL_BOX) 2f * density else density

    /** Text colour: today's when keepsTodayInk, else whichever of a or b contrasts more with behind. */
    fun ink(look: Look, behind: Int, today: Int, a: Int, b: Int, ratio: (Int, Int) -> Double): Int =
        if (keepsTodayInk(look)) today else if (ratio(a, behind) >= ratio(b, behind)) a else b
}

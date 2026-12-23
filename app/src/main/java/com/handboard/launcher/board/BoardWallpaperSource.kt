package com.handboard.launcher.board

/** Where the home wallpaper comes from, and how labels stay readable on it. Pure; no Android imports. */
object BoardWallpaperSource {
    const val KEY = "set:wpSource"
    const val ROW_LABEL = "Wallpaper source"
    const val PICK_TITLE = "Choose wallpaper"
    const val PLATE_ALPHA = 0xE0
    const val MIN_CONTRAST = 4.5
    /** Bounds of any wallpaper pixel; used only to prove contrast, never drawn. */
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val BLACK = 0xFF000000.toInt()

    enum class Mode(val label: String) { BUILT_IN("Built-in"), SYSTEM("System wallpaper") }

    /** Choices of "Wallpaper source", in row order. */
    fun modes(): List<Pair<String, String>> = Mode.values().map { it.label to it.label }

    /** Saved text, trimmed, any case; anything else is BUILT_IN (today's look). */
    fun mode(saved: Any?): Mode {
        val s = (saved as? String)?.trim() ?: return Mode.BUILT_IN
        return Mode.values().firstOrNull { it.label.equals(s, ignoreCase = true) } ?: Mode.BUILT_IN
    }

    fun fromPrefs(all: Map<String, *>): Mode = mode(all[KEY])

    fun showsSystem(mode: Mode): Boolean = mode == Mode.SYSTEM

    fun needsPlate(mode: Mode): Boolean = mode == Mode.SYSTEM

    /** After the picker: a changed or unknown (<0) wallpaper id means the user set one. */
    fun afterPicker(mode: Mode, idBefore: Int, idAfter: Int): Mode =
        if (idBefore < 0 || idAfter < 0 || idAfter != idBefore) Mode.SYSTEM else mode

    /** Dim alpha; the same in both modes. */
    fun dimAlpha(mode: Mode, on: Boolean, percent: Int): Int = when (mode) {
        Mode.BUILT_IN, Mode.SYSTEM -> BoardDim.alpha(on, percent)
    }

    /** fill (with alpha) over an opaque colour. */
    fun over(fill: Int, under: Int): Int {
        val a = (fill ushr 24) and 0xFF
        fun ch(s: Int): Int = (a * ((fill shr s) and 0xFF) + (255 - a) * ((under shr s) and 0xFF) + 127) / 255
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun plateFill(plate: Int): Int = (PLATE_ALPHA shl 24) or (plate and 0x00FFFFFF)

    /** Plate colour: light or dark, whichever is further from the label ink. */
    fun plate(ink: Int, light: Int, dark: Int, ratio: (Int, Int) -> Double): Int =
        if (ratio(ink, light) >= ratio(ink, dark)) light else dark

    /** Lowest contrast of ink on the plate over any wallpaper. */
    fun worst(ink: Int, plate: Int, ratio: (Int, Int) -> Double): Double {
        val f = plateFill(plate)
        return minOf(ratio(ink, over(f, WHITE)), ratio(ink, over(f, BLACK)))
    }

    /** Text colour on the plate: the user's ink when it reaches MIN_CONTRAST, else light or dark. */
    fun ink(ink: Int, plate: Int, light: Int, dark: Int, ratio: (Int, Int) -> Double): Int {
        if (worst(ink, plate, ratio) >= MIN_CONTRAST) return ink
        return if (worst(light, plate, ratio) >= worst(dark, plate, ratio)) light else dark
    }
}

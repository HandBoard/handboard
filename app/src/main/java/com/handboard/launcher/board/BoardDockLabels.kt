package com.handboard.launcher.board

/** Dock app names: Show labels, Label colour, Label font (Settings, Dock, Icons). Pure; no Android imports. */
object BoardDockLabels {
    /** Saved key of "Show labels". */
    const val SHOW_KEY = "set:dockLabel"
    /** Saved key of "Label colour". */
    const val COLOR_KEY = "set:dockLabelColor"
    /** Saved key of "Label font". */
    const val FONT_KEY = "set:dockLabelFont"
    /** Row default of "Label font"; it means today's bitmap font. */
    const val TODAY_FONT = "pixel"
    /** Smallest icon, as a share of today's tile, when labels are shown. */
    const val MIN_ICON = 0.6f
    /** Least contrast between label text and the fill under it (AA). */
    const val MIN_CONTRAST = 4.5

    /** Parsed look; the defaults are today's dock (no labels). font null = today's font, color null = rail ink. */
    data class Look(val shown: Boolean = false, val color: Int? = null, val font: String? = null)

    /** Choices of "Label font", in row order. */
    fun fonts(): List<Pair<String, String>> = listOf("System" to "System", "pixel" to "pixel",
        "Condensed" to "Condensed", "Medium" to "Medium", "Light" to "Light", "Black" to "Black")

    /** Canonical font choice ignoring case and spaces; null for missing, unknown, non-text or today's font. */
    fun font(saved: Any?): String? {
        val s = (saved as? String)?.trim() ?: return null
        val hit = fonts().firstOrNull { it.first.equals(s, ignoreCase = true) }?.first ?: return null
        return if (hit == TODAY_FONT) null else hit
    }

    /** All three saved values of the prefs map to one look. */
    fun look(all: Map<String, *>): Look = Look(
        BoardDockRules.flag(all[SHOW_KEY], false),
        BoardDrawerLabelStyle.color(all[COLOR_KEY] as? String),
        font(all[FONT_KEY]))

    /** True when the look draws exactly today's dock. */
    fun isDefault(look: Look): Boolean = look == Look()

    /** Icon size with a label line under it inside a band; never above tile, never below MIN_ICON of it. */
    fun labelled(tile: Float, band: Float, line: Float, gap: Float): Float =
        maxOf(tile * MIN_ICON, minOf(tile, band - line - gap))

    /** Label text size that still fits under the smallest icon. */
    fun textSize(want: Float, band: Float, tile: Float, gap: Float): Float =
        maxOf(0f, minOf(want, band - tile * MIN_ICON - gap))

    /** Icon size while the labels spring in: t 0 = today's tile, t 1 = labelled. */
    fun icon(tile: Float, labelled: Float, t: Float): Float = tile + (labelled - tile) * t

    /** Text colour: the chosen colour, else today's rail ink. */
    fun ink(color: Int?, today: Int): Int = color ?: today

    /** Fill under the label: preferred if it gives MIN_CONTRAST with ink, else whichever of a or b contrasts more. */
    fun backing(ink: Int, preferred: Int, a: Int, b: Int, ratio: (Int, Int) -> Double): Int =
        if (ratio(ink, preferred) >= MIN_CONTRAST) preferred else if (ratio(ink, a) >= ratio(ink, b)) a else b
}

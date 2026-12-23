package com.handboard.launcher.board

/** Widget look settings: Padding, Round corners, Corner radius, Frame. Pure; no Android imports. */
object BoardWidgetLook {
    const val PAD_KEY = "set:wPad"
    const val ROUND_KEY = "set:wRound"
    const val RADIUS_KEY = "set:wRadius"
    const val FRAME_KEY = "set:wFrame"

    enum class Pad(val label: String) { NONE("None"), SMALL("Small"), MEDIUM("Medium"), LARGE("Large"), EXTRA("Extra large") }

    /** Parsed look; the defaults are today's tiles. */
    data class Look(
        val padding: Pad = Pad.NONE,
        val round: Boolean = false,
        val radiusDp: Int = 8,
        val frame: Boolean = false
    )

    /** Choices of "Widget padding", in row order. */
    fun pads(): List<Pair<String, String>> = Pad.values().map { it.label to it.label }

    /** Pad ignoring case and spaces; missing, unknown or non-text gives NONE. */
    fun pad(saved: Any?): Pad {
        val s = (saved as? String)?.trim() ?: return Pad.NONE
        return Pad.values().firstOrNull { it.label.equals(s, ignoreCase = true) } ?: Pad.NONE
    }

    /** A Boolean, or the text "true"/"false"; anything else gives fallback. */
    fun flag(saved: Any?, fallback: Boolean): Boolean = when (saved) {
        is Boolean -> saved
        is String -> when (saved.trim().lowercase()) { "true" -> true; "false" -> false; else -> fallback }
        else -> fallback
    }

    /** All four saved values of the prefs map to one look. */
    fun look(all: Map<String, *>): Look =
        Look(
            pad(all[PAD_KEY]),
            flag(all[ROUND_KEY], false),
            (all[RADIUS_KEY] as? Number)?.toInt() ?: 8,
            flag(all[FRAME_KEY], false)
        )

    fun isDefault(look: Look): Boolean = look == Look()

    /** True when every widget is drawn exactly as today (no padding, no round, no frame). */
    fun drawsToday(look: Look): Boolean = look == Look()

    /** Padding in px for a given pad level and density. */
    fun paddingPx(pad: Pad, density: Float): Float = when (pad) {
        Pad.NONE -> 0f
        Pad.SMALL -> 4f * density
        Pad.MEDIUM -> 8f * density
        Pad.LARGE -> 12f * density
        Pad.EXTRA -> 16f * density
    }

    /** Corner radius in px. */
    fun radiusPx(radiusDp: Int, density: Float): Float = radiusDp * density
}

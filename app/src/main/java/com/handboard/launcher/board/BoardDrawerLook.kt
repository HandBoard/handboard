package com.handboard.launcher.board

/** Pure rules for the app drawer look. */
object BoardDrawerLook {
    enum class Style { CARD, TRANSPARENT, FULL }

    data class Look(
        val style: Style = Style.CARD,
        val columns: Int = 0,
        val iconScale: Float = 1f,
        val labels: Boolean = true
    )

    /** Maps the user's choices to a Look. */
    fun look(style: String?, columns: Int, iconSize: Int, labels: Boolean): Look {
        val s = when (style) {
            "Transparent" -> Style.TRANSPARENT
            "Full screen" -> Style.FULL
            else -> Style.CARD
        }
        val c = if (columns == 0) 0 else columns.coerceIn(3, 12)
        val scale = iconSize.coerceIn(50, 150) / 100f
        return Look(s, c, scale, labels)
    }

    /** Number of columns for a given width and cell size. */
    fun columns(look: Look, width: Float, cell: Float): Int {
        val auto = Math.max(1, (width / cell).toInt())
        return if (look.columns == 0) auto else look.columns.coerceAtMost(maxOf(1, (width / (cell * 0.6f)).toInt()))
    }

    /** Icon size inside a column. */
    fun icon(look: Look, tile: Float, columnWidth: Float): Float =
        minOf(tile * look.iconScale, columnWidth * 0.92f)

    /** Row height including label space. */
    fun rowHeight(look: Look, icon: Float, density: Float): Float =
        icon + (if (look.labels) 36f else 16f) * density

    data class Frame(val width: Float, val height: Float, val alpha: Int)

    /** Frame dimensions for a style. */
    fun frame(style: Style): Frame = when (style) {
        Style.CARD -> Frame(0.84f, 0.86f, 255)
        Style.TRANSPARENT -> Frame(0.84f, 0.86f, 150)
        Style.FULL -> Frame(1f, 1f, 255)
    }
}

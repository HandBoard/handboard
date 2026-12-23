package com.handboard.launcher.board

/** Home page marks: style, size, a place clear of the dock, finger-to-page scrubbing. Pure; no Android imports. */
object BoardPageIndicator {
    const val STYLE_KEY = "set:piStyle"
    const val POS_KEY = "set:piPos"
    const val LABEL = "Page indicator"
    enum class Style(val label: String) { DOTS("Dots"), LINE("Line"), NUMBERS("Numbers"), NONE("None") }
    enum class Place(val label: String) { ABOVE_DOCK("Above dock"), TOP("Top of screen") }
    data class Look(val style: Style = Style.DOTS, val place: Place = Place.ABOVE_DOCK)

    fun styles(): List<Pair<String, String>> = Style.values().map { it.label to it.label }
    fun places(): List<Pair<String, String>> = Place.values().map { it.label to it.label }
    fun style(saved: Any?): Style {
        val s = (saved as? String)?.trim() ?: return Style.DOTS
        return Style.values().firstOrNull { it.label.equals(s, ignoreCase = true) } ?: Style.DOTS
    }
    fun place(saved: Any?): Place {
        val s = (saved as? String)?.trim() ?: return Place.ABOVE_DOCK
        return Place.values().firstOrNull { it.label.equals(s, ignoreCase = true) } ?: Place.ABOVE_DOCK
    }
    fun look(all: Map<String, *>): Look = Look(style(all[STYLE_KEY]), place(all[POS_KEY]))
    fun isDefault(look: Look): Boolean = look == Look()

    /** Marks are drawn for two or more pages, in every style but NONE. */
    fun draws(style: Style, pages: Int): Boolean = style != Style.NONE && pages >= 2

    /** Width of the marks in px, never more than roomPx. textPx = measured width of "12 / 12". */
    fun width(style: Style, pages: Int, dotPx: Float, textPx: Float, roomPx: Float): Float {
        if (!draws(style, pages) || roomPx <= 0f) return 0f
        val want = when (style) {
            Style.DOTS -> pages * 2f * dotPx
            Style.LINE -> pages * 3f * dotPx
            Style.NUMBERS -> textPx + 2f * dotPx
            Style.NONE -> 0f
        }
        return minOf(want, roomPx)
    }
    /** Room for one page in Dots and Line. */
    fun step(width: Float, pages: Int): Float = if (pages <= 0) 0f else width / pages
    /** Dot size: the wanted size, smaller when the step is tight. */
    fun dot(dotPx: Float, step: Float): Float = minOf(dotPx, step * 0.5f)
    /** Strip height: at least the touch target; 0 for NONE. */
    fun height(style: Style, dotPx: Float, textLinePx: Float, minTargetPx: Float): Float = when (style) {
        Style.NONE -> 0f
        Style.NUMBERS -> maxOf(minTargetPx, textLinePx)
        Style.DOTS, Style.LINE -> maxOf(minTargetPx, 2f * dotPx)
    }
    /** Top of the strip; ABOVE_DOCK ends gapPx above the dock top. */
    fun top(place: Place, height: Float, statusPx: Float, dockTopPx: Float, gapPx: Float): Float = when (place) {
        Place.TOP -> statusPx + gapPx
        Place.ABOVE_DOCK -> maxOf(statusPx, dockTopPx - gapPx - height)
    }
    fun left(areaLeft: Float, areaRight: Float, width: Float): Float = areaLeft + (areaRight - areaLeft - width) / 2f
    /** Touch width: at least the target, never wider than the room; 0 when nothing is drawn. */
    fun hitWidth(width: Float, minTargetPx: Float, roomPx: Float): Float =
        if (width <= 0f) 0f else minOf(roomPx, maxOf(width, minTargetPx))
    fun catches(style: Style, pages: Int, x: Float, y: Float, left: Float, top: Float, width: Float, height: Float): Boolean =
        draws(style, pages) && width > 0f && height > 0f && x >= left && x <= left + width && y >= top && y <= top + height
    fun fraction(x: Float, left: Float, width: Float): Float = if (width <= 0f) 0f else ((x - left) / width).coerceIn(0f, 1f)
    fun pageAt(x: Float, left: Float, width: Float, pages: Int): Int =
        if (pages <= 1) 0 else minOf(pages - 1, (fraction(x, left, width) * pages).toInt())
    fun numbers(page: Int, pages: Int): String = "${page + 1} / $pages"
    fun spoken(page: Int, pages: Int): String = "$LABEL, page ${page + 1} of $pages"
}

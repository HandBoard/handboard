package com.handboard.launcher.board

/** Pure rule for where a long-press menu goes so that all of it is on screen. No Android imports; all values in px. */
object BoardMenuFit {
    /** Start of a rectangle, moved as little as possible so that it lies between the margins. */
    private fun place(start: Int, size: Int, screen: Int, edge: Int): Int {
        val low = edge
        val high = screen - edge - size
        return when {
            high < low -> low
            start < low -> low
            start > high -> high
            else -> start
        }
    }

    /** Left edge of a menu of this width; the anchor's left is kept when the menu fits. */
    fun left(anchorLeft: Int, width: Int, screenWidth: Int, edge: Int): Int =
        place(anchorLeft, width, screenWidth, edge)

    /** Top edge of a menu of this height; the anchor's top is kept when the menu fits. */
    fun top(anchorTop: Int, height: Int, screenHeight: Int, edge: Int): Int =
        place(anchorTop, height, screenHeight, edge)

    /** True when the rectangle lies inside the screen with the margin on every side. */
    fun fits(left: Int, top: Int, width: Int, height: Int, screenWidth: Int, screenHeight: Int, edge: Int): Boolean =
        left >= edge && top >= edge && left + width <= screenWidth - edge && top + height <= screenHeight - edge
}

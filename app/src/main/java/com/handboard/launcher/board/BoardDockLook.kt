package com.handboard.launcher.board

/** Determines whether the dock background bar should be drawn. */
object BoardDockLook {
    fun barVisible(showBackground: Boolean, dragging: Boolean): Boolean = showBackground || dragging
}

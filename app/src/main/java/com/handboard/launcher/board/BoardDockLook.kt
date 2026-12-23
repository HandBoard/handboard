package com.handboard.launcher.board

/** Determines whether the dock background bar should be drawn. */
object BoardDockLook {
    const val KEY = "set:dockBgOn"
    fun barVisible(showBackground: Boolean, dragging: Boolean): Boolean = showBackground || dragging
}

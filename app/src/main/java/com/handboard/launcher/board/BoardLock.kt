package com.handboard.launcher.board

/** Pure rule for the "Lock desktop" setting: what a held tile may do. */
object BoardLock {
    /** What happens when a held tile is let go. */
    enum class Release { MENU, DROP, NOTHING }

    /** True when a held tile follows the finger. */
    fun follows(locked: Boolean): Boolean = !locked

    /** In place opens the menu or folder; a drag drops the tile, or does nothing when locked. */
    fun onRelease(locked: Boolean, movedPx: Double, slopPx: Double): Release = when {
        movedPx < slopPx -> Release.MENU
        locked -> Release.NOTHING
        else -> Release.DROP
    }
}

package com.handboard.launcher.board

object BoardFontScale {
    /** A size drawn by the app itself (canvas text, an icon beside text), grown by the system font scale. Not for TextView.textSize: that is in sp and already grows. */
    fun scaled(baseSp: Float, fontScale: Float): Float = if (fontScale <= 0) baseSp else baseSp * fontScale
}

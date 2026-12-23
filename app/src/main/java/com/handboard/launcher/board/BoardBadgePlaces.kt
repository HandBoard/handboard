package com.handboard.launcher.board

/** Where notification badges show: Home screen and Dock (Settings, Notification badges). Pure; no Android imports. */
object BoardBadgePlaces {
    /** Saved key of "Home screen". */
    const val HOME_KEY = "set:bdHome"
    /** Saved key of "Dock". */
    const val DOCK_KEY = "set:bdDock"

    /** The places a badge can be drawn by this rule. */
    enum class Where { HOME, DOCK }

    /** Parsed choices; the defaults are today's look (badges everywhere). */
    data class Places(val home: Boolean = true, val dock: Boolean = true)

    /** Both saved values of the prefs map; missing or odd values mean shown. */
    fun places(all: Map<String, *>): Places =
        Places(BoardDockRules.flag(all[HOME_KEY], true), BoardDockRules.flag(all[DOCK_KEY], true))

    /** True when the choices draw exactly today's badges. */
    fun isDefault(places: Places): Boolean = places == Places()

    /** True when a badge is drawn at this place for an app that has a notification. */
    fun shows(places: Places, where: Where, hasNote: Boolean): Boolean = hasNote && when (where) {
        Where.HOME -> places.home
        Where.DOCK -> places.dock
    }
}

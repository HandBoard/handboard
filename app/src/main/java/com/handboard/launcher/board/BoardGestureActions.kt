package com.handboard.launcher.board

object BoardGestureActions {
    const val KEY_UP = "set:gestureSwipeUp"
    const val KEY_DOWN = "set:gestureSwipeDown"
    const val KEY_DOUBLE = "set:gestureDoubleTap"
    const val KEY_PINCH = "set:gesturePinch"
    const val KEY_UP_APP = "set:gestureSwipeUpApp"
    const val KEY_DOWN_APP = "set:gestureSwipeDownApp"
    const val KEY_DOUBLE_APP = "set:gestureDoubleTapApp"
    const val KEY_PINCH_APP = "set:gesturePinchApp"

    const val DRAWER = "drawer"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val QUICK_SETTINGS = "quick_settings"
    const val OVERVIEW = "overview"
    const val SETTINGS = "settings"
    const val APP = "app"
    const val NONE = "none"

    private val ALL_ACTIONS = setOf(DRAWER, SEARCH, NOTIFICATIONS, QUICK_SETTINGS, OVERVIEW, SETTINGS, APP, NONE)

    fun defaultFor(gesture: String): String = when (gesture) {
        "swipeUp" -> DRAWER
        "swipeDown" -> NOTIFICATIONS
        "doubleTap" -> NONE
        "pinch" -> NONE
        else -> NONE
    }

    fun action(saved: String?, default: String): String = saved?.takeIf { it in ALL_ACTIONS } ?: default

    fun appFor(savedApp: String?): String? = savedApp?.takeIf { it.isNotEmpty() }

    fun shouldRun(action: String): Boolean = action != NONE
}

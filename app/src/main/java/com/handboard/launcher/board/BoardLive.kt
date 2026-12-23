package com.handboard.launcher.board

/**
 * The settings that really do something. A row whose key is not here is not shown: a choice that is saved and then ignored is worse than none.
 * BoardLiveTest reads the source and fails when a key is listed that nothing outside Settings uses.
 */
object BoardLive {
    /** Read by the home screen, dock, drawer or launcher under set:<key>. */
    val KEYS = setOf(
        "lock", "newApps", "scrollFx", "scrollSpeed", "wpDim", "wpDimAmt", "wpSource", "homeIconSize", "homeLabelSize", "homeLabelLines", "homeLabelColor", "homeLabelShadow", "homeLabelBg",
        "iconPack", "dockIconSize", "dockBgOn", "dockShow", "dockPages", "dockInfinite", "drSort", "still", "haptics", "gSwUp", "gSwDown", "gSw2Up", "gSw2Down", "gPinchIn", "gPinchOut",
        "dockLabel", "dockLabelColor", "dockLabelFont",
        "gridRows", "gridCols", "gDouble", "badgeColor", "badgePos", "badgeSize", "icShape", "padW", "padH", "orient", "fPreview", "fBg", "fBgAlpha", "fIconScale", "fIconSize", "fLabel", "fLabelSize", "fCols", "fAutoClose", "homeLabelFont", "lpShortcuts", "lpMax", "lpEdit", "lpInfo", "jiggle", "swUpIcon", "swDownIcon", "drStyle", "drCols", "drIconSize", "drLabel", "drLabelSize", "drLabelLines", "drLabelColor", "drLabelBg", "sbStyle", "sbColor", "sbAlpha",
        "icPack", "icTheme", "accent", "fontFamily", "fontScale", "bdHome", "bdDock", "wSnap", "wHandles", "wPad", "wRound", "wRadius", "wFrame", "wPinSc", "wPinReq", "piStyle", "piPos"
    )

    /** Handled by the launcher itself, not through a set: key. */
    val OWN = setOf("night", "theme", "uiFont", "names", "badgesOn", "badgeStyle", "manageHidden", "homePages", "editHome")

    /** Settings turns see-through while one of these is dragged, so the real home screen shows the change. */
    val PEEK = setOf("padW", "padH", "fBgAlpha", "fIconScale", "gridRows", "gridCols", "wpDimAmt", "homeIconSize", "dockIconSize", "badgeSize")

    /** Shown: information, actions that lead somewhere, and choices that take effect. */
    fun shown(type: String, key: String?, hasAction: Boolean): Boolean = when (type) {
        "info" -> true
        "action" -> hasAction
        else -> key in KEYS || key in OWN
    }
}

package com.handboard.launcher.board

/** Minimum number of apps required for a folder to remain a folder. */
object BoardFolders {
    const val MIN_APPS = 2

    /** Returns true if the folder should stay open with the given number of apps. */
    fun staysFolder(appCount: Int): Boolean = appCount >= MIN_APPS

    /** Replaces the folder token in the order list with the single app token. */
    fun reorder(order: List<String>, folderName: String, appPkg: String): List<String> {
        val folderToken = "f:$folderName"
        val appToken = "a:$appPkg"
        return order.mapIndexed { _, token -> if (token == folderToken) appToken else token }
    }
}

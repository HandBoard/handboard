package com.handboard.launcher.board

/** Pure rules for the saved icon pack choice. */
object BoardIconPackChoice {
    /** Prefs key of the chosen pack package; empty means theme tiles. */
    const val KEY = "set:iconPack"

    /** Reads the saved value; a missing key gives "". */
    fun saved(raw: String?): String = raw?.trim().orEmpty()

    /** The pack to draw with: the saved one if it is installed, else "" (theme tiles). */
    fun active(saved: String, installed: Collection<String>): String =
        if (saved.isNotEmpty() && saved in installed) saved else ""

    /** Packs (package to label) without duplicates, sorted by label then package. */
    fun sorted(packs: List<Pair<String, String>>): List<Pair<String, String>> =
        packs.distinctBy { it.first }.sortedWith(compareBy({ it.second.lowercase() }, { it.first }))
}

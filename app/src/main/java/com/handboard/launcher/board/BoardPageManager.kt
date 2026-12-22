package com.handboard.launcher.board

import android.content.SharedPreferences

/** Pure logic for managing home pages: add, remove, reorder, set default, undo. */
object BoardPageManager {
    const val ORDER_KEY = "set:pageOrder"
    const val DEFAULT_KEY = "set:pageDefault"
    const val UNDO_MS = 5000L

    /** Holds a removed page so it can be restored within the undo window. */
    data class PageUndo(val id: String, val index: Int)

    /** Reads the saved order of page IDs. Returns an empty list if missing or malformed. */
    fun loadOrder(prefs: SharedPreferences): List<String> =
        prefs.getString(ORDER_KEY, "")?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()

    /** Writes the order of page IDs back to SharedPreferences. */
    fun saveOrder(order: List<String>, prefs: SharedPreferences) {
        prefs.edit().putString(ORDER_KEY, order.joinToString("\n")).apply()
    }

    /** Reads the saved default page index. Defaults to 0. */
    fun loadDefault(prefs: SharedPreferences): Int =
        prefs.getInt(DEFAULT_KEY, 0).coerceAtLeast(0)

    /** Writes the default page index back to SharedPreferences. */
    fun saveDefault(index: Int, prefs: SharedPreferences) {
        prefs.edit().putInt(DEFAULT_KEY, index.coerceAtLeast(0)).apply()
    }

    /** Adds a new page ID to the order if it is not already present. */
    fun addPage(id: String, order: List<String>): List<String> =
        if (id in order) order else order + id

    /** Removes a page ID from the order and returns the undo record. */
    fun removePage(id: String, order: List<String>): Pair<List<String>, PageUndo?> {
        val idx = order.indexOf(id)
        return if (idx >= 0) {
            order.toMutableList().apply { removeAt(idx) } to PageUndo(id, idx)
        } else {
            order to null
        }
    }

    /** Moves a page from one index to another. Returns the new order. */
    fun reorder(order: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (fromIndex < 0 || toIndex < 0 || fromIndex >= order.size || toIndex >= order.size) return order
        if (fromIndex == toIndex) return order
        val list = order.toMutableList()
        val item = list.removeAt(fromIndex)
        list.add(toIndex.coerceIn(0, list.size), item)
        return list
    }

    /** Clamps a requested default index to the valid range for the current page count. */
    fun setDefault(index: Int, pageCount: Int): Int = index.coerceIn(0, maxOf(pageCount - 1, 0))

    /** Restores a removed page at its original index. Clears the undo record. */
    fun undoDelete(undo: PageUndo?, order: List<String>): Pair<List<String>, PageUndo?> {
        if (undo == null) return order to null
        val list = order.toMutableList()
        val idx = undo.index.coerceIn(0, list.size)
        list.add(idx, undo.id)
        return list to null
    }

    /** True when the undo window has expired. */
    fun isUndoExpired(shownAt: Long, now: Long): Boolean = now - shownAt >= UNDO_MS
}

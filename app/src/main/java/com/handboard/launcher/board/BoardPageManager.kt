package com.handboard.launcher.board

import android.content.SharedPreferences

/**
 * Pure logic for the home pages: add, remove (with one undo step), reorder and the default page.
 * Each page has a stable id (the order it was added in); positions are what the user sees.
 * The default page follows its page through a reorder.
 */
class BoardPageManager {
    private val order = ArrayList<Int>()          // page ids by position
    private var nextId = 0
    private var defaultId = -1
    private var undo: Pair<Int, Int>? = null      // removed id to its old position

    val pageCount: Int get() = order.size

    /** Position of the default page, 0 when none is set or it was removed. */
    val defaultPage: Int get() = order.indexOf(defaultId).coerceAtLeast(0)

    /** Appends a new page; returns its position. */
    fun addPage(): Int { order.add(nextId++); return order.size - 1 }

    /** Removes the page at [position]; it can be restored once with [undoRemove]. */
    fun removePage(position: Int) {
        if (position !in order.indices) return
        undo = order.removeAt(position) to position
        restored = false
    }

    /**
     * Restores the last removed page at its old position. A second undo takes that back again
     * (the page stays removed), so the restore happens once per remove, never as a duplicate.
     */
    fun undoRemove() {
        val (id, at) = undo ?: return
        if (restored) {
            order.remove(id)
        } else {
            order.add(at.coerceIn(0, order.size), id)
        }
        restored = !restored
    }
    private var restored = false

    /** Moves the page at [from] to [to]; invalid positions do nothing. */
    fun reorderPage(from: Int, to: Int) {
        if (from !in order.indices || to !in order.indices || from == to) return
        order.add(to, order.removeAt(from))
    }

    /** Current position of the page with id [pageId] (the n-th page added), -1 if it is gone. */
    fun getPageIndex(pageId: Int): Int = order.indexOf(pageId)

    /** Makes the page at [position] the default; invalid positions do nothing. */
    fun setDefaultPage(position: Int) {
        if (position in order.indices) defaultId = order[position]
    }

    /** Grows or shrinks to [count] pages (the home derives its pages from the saved layout). */
    fun syncCount(count: Int) {
        while (order.size < count) addPage()
        while (order.size > count) order.removeAt(order.size - 1)
    }

    companion object {
        const val DEFAULT_KEY = "set:pageDefault"
        const val UNDO_MS = 5000L

        /** Reads the saved default page position. Defaults to 0. */
        fun loadDefault(prefs: SharedPreferences): Int = prefs.getInt(DEFAULT_KEY, 0).coerceAtLeast(0)

        /** Writes the default page position. */
        fun saveDefault(index: Int, prefs: SharedPreferences) {
            prefs.edit().putInt(DEFAULT_KEY, index.coerceAtLeast(0)).apply()
        }

        /** True when the undo window has expired. */
        fun isUndoExpired(shownAt: Long, now: Long): Boolean = now - shownAt >= UNDO_MS
    }
}

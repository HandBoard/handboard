package com.handboard.launcher.board

/** Edit mode of the home: select several tiles, then move them together or put them in one folder. Pure rules, no Android imports. */
object BoardEditMode {
    const val MAX_UNDO = 10
    /** A folder holds this many apps at most. */
    const val FOLDER_MAX = 12

    /** One edit session: on or off, the selected tiles in the order they were tapped, and the layouts before each move. */
    class State {
        var isActive = false
            private set
        private val picked = LinkedHashSet<String>()
        private val moves = ArrayList<List<String>>()
        val selected: Set<String> get() = picked
        val undoStack: List<List<String>> get() = moves

        fun toggleActive() { isActive = !isActive; picked.clear(); moves.clear() }

        /** Selects the tile, or takes it out of the selection. */
        fun select(token: String) { if (isActive && !picked.add(token)) picked.remove(token) }
        fun clearSelection() = picked.clear()
        /** Forgets selected tiles that are no longer on the home. */
        fun keepOnly(tokens: Set<String>) { picked.retainAll(tokens) }

        fun recordMove(before: List<String>, after: List<String>) {
            if (before == after) return
            moves.add(before.toList()); while (moves.size > MAX_UNDO) moves.removeAt(0)
        }
        fun canUndo(): Boolean = moves.isNotEmpty()
        fun undo(): List<String>? = if (moves.isEmpty()) null else moves.removeAt(moves.size - 1)
    }

    /**
     * Moves the tiles that are [picked] to leaf [to], in front of [before] when that tile is there, else to its end. They keep their order.
     * Nothing is lost: a leaf that gets too full hands tiles on to the next one.
     */
    fun <T> moveGroup(leaves: List<List<T>>, to: Int, before: T?, fits: (List<T>) -> Boolean = { it.size <= BoardPageLayout.LEAF_SIZE }, picked: (T) -> Boolean): List<List<T>> {
        if (to < 0) return leaves
        val group = leaves.flatten().filter(picked)
        val out = leaves.map { l -> l.filterNot(picked).toMutableList() }.toMutableList()
        while (out.size <= to) out.add(ArrayList())
        val at = if (before == null) -1 else out[to].indexOfFirst { it === before || it == before }
        out[to].addAll(if (at >= 0) at else out[to].size, group)
        return BoardPageLayout.fit(out, fits)
    }

    /** True when the selection can become one folder: two or more apps, no folders, not too many. */
    fun canFolder(selected: Collection<String>): Boolean = selected.size in 2..FOLDER_MAX && selected.all { it.startsWith("a:") }
}

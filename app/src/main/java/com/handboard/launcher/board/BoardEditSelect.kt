package com.handboard.launcher.board

/** Pure logic for tile selection and group movement in edit mode. */
object BoardEditSelect {
    /** Set of selected package names. */
    var selected = emptySet<String>()

    /** Touch coordinates when the drag started. */
    private var dragStartX = 0f
    private var dragStartY = 0f

    /** Toggles a tile's selection. Returns true if it is now selected. */
    fun toggle(pkg: String): Boolean {
        selected = if (pkg in selected) selected - pkg else selected + pkg
        return pkg in selected
    }

    /** Clears all selections and drag state. */
    fun clear() {
        selected = emptySet()
        dragStartX = 0f
        dragStartY = 0f
    }

    /** Records the finger position that starts a group drag. */
    fun startDrag(x: Float, y: Float) {
        dragStartX = x
        dragStartY = y
    }

    /** Calculates the cumulative offset for the dragged group. */
    fun groupOffset(currentX: Float, currentY: Float): Pair<Float, Float> {
        return currentX - dragStartX to currentY - dragStartY
    }
}

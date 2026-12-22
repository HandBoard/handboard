package com.handboard.launcher.board

/** Pure edit-mode state: selection, group dragging and undo. */
object BoardEditMode {
    const val DONE_LABEL = "Done"
    const val UNDO_LABEL = "Undo"
    const val REDO_LABEL = "Redo"
    const val REMOVE_LABEL = "Remove"
    const val EDIT_LABEL = "Edit mode"
    const val BACK_LABEL = "Back"
    const val SELECTED_LABEL = "Selected"
    const val MAX_UNDO = 20
    const val SELECTED_SCALE = 1.05f

    private val selectedSet = LinkedHashSet<String>()
    private val undoHistory = ArrayList<BoardUndoState>()
    private val redoHistory = ArrayList<BoardUndoState>()

    var active = false
    var dragging = false

    private var dragStartX = 0f
    private var dragStartY = 0f
    private var offsetX = 0f
    private var offsetY = 0f
    private var lastUndoState: BoardUndoState? = null
    private var lastRedoState: BoardUndoState? = null

    val selected: List<String>
        get() = selectedSet.toList()

    val selection: List<String>
        get() = selectedPackages()

    val undoStack: List<BoardUndoState>
        get() = undoHistory.toList()

    val redoStack: List<BoardUndoState>
        get() = redoHistory.toList()

    fun reset() {
        active = false
        dragging = false
        selectedSet.clear()
        undoHistory.clear()
        redoHistory.clear()
        dragStartX = 0f
        dragStartY = 0f
        offsetX = 0f
        offsetY = 0f
        lastUndoState = null
        lastRedoState = null
    }

    fun enter(): Boolean {
        if (active) return false
        active = true
        return true
    }

    fun exit(): Boolean {
        if (!active) return false
        active = false
        dragging = false
        selectedSet.clear()
        return true
    }

    fun done(): Boolean = exit()
    fun back(): Boolean = exit()

    fun toggle(pkg: String): Boolean {
        if (!active) return false
        if (selectedSet.contains(pkg)) {
            selectedSet.remove(pkg)
            return false
        }
        selectedSet.add(pkg)
        return true
    }

    fun select(pkg: String): Boolean {
        if (!active) return false
        return selectedSet.add(pkg)
    }

    fun deselect(pkg: String): Boolean {
        if (!active) return false
        return selectedSet.remove(pkg)
    }

    fun selectAll(packages: List<String>): Boolean {
        if (!active) return false
        for (pkg in packages) selectedSet.add(pkg)
        return true
    }

    fun deselectAll(packages: List<String>): Boolean {
        if (!active) return false
        for (pkg in packages) selectedSet.remove(pkg)
        return true
    }

    fun toggleAll(packages: List<String>): Boolean {
        if (!active) return false
        for (pkg in packages) toggle(pkg)
        return true
    }

    fun clearSelection() {
        selectedSet.clear()
    }

    fun isSelected(pkg: String): Boolean = selectedSet.contains(pkg)
    fun selectedPackages(): List<String> = selectedSet.toList()
    fun selectedCount(): Int = selectedSet.size
    fun hasSelection(): Boolean = selectedSet.isNotEmpty()

    fun canStartDrag(): Boolean = active && selectedSet.isNotEmpty()
    fun canDragGroup(): Boolean = canStartDrag()
    fun isDraggable(): Boolean = canStartDrag()

    fun startDrag(x: Float, y: Float): Boolean {
        if (!canStartDrag()) return false
        dragging = true
        dragStartX = x
        dragStartY = y
        offsetX = 0f
        offsetY = 0f
        return true
    }

    fun startDrag(x: Float, y: Float, order: List<String>, folders: Map<String, List<String>>): Boolean {
        if (!canStartDrag()) return false
        pushUndo(order, folders)
        return startDrag(x, y)
    }

    fun beginDrag(order: List<String>, folders: Map<String, List<String>>): Boolean {
        if (!canStartDrag()) return false
        pushUndo(order, folders)
        dragging = true
        dragStartX = 0f
        dragStartY = 0f
        offsetX = 0f
        offsetY = 0f
        return true
    }

    fun moveDrag(x: Float, y: Float): Pair<Float, Float> {
        if (!dragging) return 0f to 0f
        offsetX = x - dragStartX
        offsetY = y - dragStartY
        return offsetX to offsetY
    }

    fun drag(x: Float, y: Float): Pair<Float, Float> = moveDrag(x, y)
    fun moveGroup(x: Float, y: Float): Pair<Float, Float> = moveDrag(x, y)

    fun groupOffset(currentX: Float, currentY: Float): Pair<Float, Float> = moveDrag(currentX, currentY)
    fun groupOffset(): Pair<Float, Float> = offsetX to offsetY

    fun endDrag(): Boolean {
        if (!dragging) return false
        dragging = false
        return true
    }

    fun endDrag(order: List<String>, folders: Map<String, List<String>>): Boolean {
        if (!dragging) return false
        pushUndo(order, folders)
        return endDrag()
    }

    fun commitDrag(): Boolean = endDrag()

    fun commitDrag(order: List<String>, folders: Map<String, List<String>>): Boolean {
        if (!dragging) return false
        pushUndo(order, folders)
        return endDrag()
    }

    fun cancelDrag(): Boolean {
        if (!dragging) return false
        dragging = false
        offsetX = 0f
        offsetY = 0f
        return true
    }

    fun canUndo(): Boolean = undoHistory.isNotEmpty()
    fun canRedo(): Boolean = redoHistory.isNotEmpty()

    fun undoStackDepth(): Int = undoHistory.size
    fun redoStackDepth(): Int = redoHistory.size
    fun undoCount(): Int = undoHistory.size
    fun redoCount(): Int = redoHistory.size

    fun undoStackSnapshot(): List<BoardUndoState> = undoHistory.toList()
    fun redoStackSnapshot(): List<BoardUndoState> = redoHistory.toList()

    fun undoState(): BoardUndoState? = undoHistory.lastOrNull()
    fun redoState(): BoardUndoState? = redoHistory.lastOrNull()

    fun pendingUndoOrder(): List<String> = undoState()?.tokens ?: emptyList()
    fun pendingUndoFolders(): Map<String, List<String>> = undoState()?.folders ?: emptyMap()
    fun pendingRedoOrder(): List<String> = redoState()?.tokens ?: emptyList()
    fun pendingRedoFolders(): Map<String, List<String>> = redoState()?.folders ?: emptyMap()

    fun lastUndo(): BoardUndoState? = lastUndoState
    fun lastRedo(): BoardUndoState? = lastRedoState

    fun undoOrder(): List<String> = lastUndoState?.tokens ?: emptyList()
    fun undoFolders(): Map<String, List<String>> = lastUndoState?.folders ?: emptyMap()
    fun redoOrder(): List<String> = lastRedoState?.tokens ?: emptyList()
    fun redoFolders(): Map<String, List<String>> = lastRedoState?.folders ?: emptyMap()

    fun snapshot(order: List<String>, folders: Map<String, List<String>>): BoardUndoState =
        BoardUndoState(order.toList(), copyFolders(folders))

    fun pushUndo(order: List<String>, folders: Map<String, List<String>>): Boolean {
        undoHistory.add(snapshot(order, folders))
        if (undoHistory.size > MAX_UNDO) undoHistory.removeAt(0)
        redoHistory.clear()
        lastRedoState = null
        return true
    }

    fun popUndo(): BoardUndoState? {
        if (undoHistory.isEmpty()) return null
        return undoHistory.removeAt(undoHistory.size - 1)
    }

    fun popRedo(): BoardUndoState? {
        if (redoHistory.isEmpty()) return null
        return redoHistory.removeAt(redoHistory.size - 1)
    }

    fun undo(): Boolean {
        val state = popUndo()
        if (state == null) return false
        redoHistory.add(state)
        if (redoHistory.size > MAX_UNDO) redoHistory.removeAt(0)
        lastUndoState = state
        return true
    }

    fun redo(): Boolean {
        val state = popRedo()
        if (state == null) return false
        undoHistory.add(state)
        if (undoHistory.size > MAX_UNDO) undoHistory.removeAt(0)
        lastRedoState = state
        return true
    }

    fun removeBadge(pkg: String): Boolean = active && selectedSet.contains(pkg)
    fun canRemoveBadge(pkg: String): Boolean = removeBadge(pkg)
    fun canRemoveFromHome(pkg: String): Boolean = canRemoveBadge(pkg)

    fun remove(pkg: String): Boolean = false
    fun removeFromHome(pkg: String): Boolean = false

    fun doneLabel(): String = DONE_LABEL
    fun undoLabel(): String = UNDO_LABEL
    fun redoLabel(): String = REDO_LABEL
    fun removeLabel(): String = REMOVE_LABEL
    fun editLabel(): String = EDIT_LABEL
    fun backLabel(): String = BACK_LABEL
    fun selectedLabel(): String = SELECTED_LABEL

    fun doneAccessibilityLabel(): String = DONE_LABEL
    fun undoAccessibilityLabel(): String = UNDO_LABEL
    fun redoAccessibilityLabel(): String = REDO_LABEL
    fun removeAccessibilityLabel(): String = REMOVE_LABEL
    fun editAccessibilityLabel(): String = EDIT_LABEL
    fun backAccessibilityLabel(): String = BACK_LABEL
    fun selectedAccessibilityLabel(): String = SELECTED_LABEL

    fun selectedScale(): Float = SELECTED_SCALE

    private fun copyFolders(folders: Map<String, List<String>>): Map<String, List<String>> {
        val out = HashMap<String, List<String>>()
        for (entry in folders) {
            out[entry.key] = entry.value.toList()
        }
        return out
    }
}

package com.handboard.launcher.board

class HalfStepDrag {
    var active: Boolean = false
        private set

    var posX: Int = 0
        private set

    var posY: Int = 0
        private set

    val overlayVisible: Boolean
        get() = active

    fun start(onTile: Boolean, x: Int, y: Int): Boolean {
        if (!onTile) return false
        active = true
        posX = x
        posY = y
        return true
    }

    fun move(x: Int, y: Int): Boolean {
        if (!active) return false
        posX = x
        posY = y
        return true
    }

    fun end(x: Int, originPx: Int, cellPx: Int): Int? {
        if (!active) return null
        active = false
        return BoardHalfStep.snapIndex(x, originPx, cellPx)
    }

    fun cancel() {
        active = false
    }
}

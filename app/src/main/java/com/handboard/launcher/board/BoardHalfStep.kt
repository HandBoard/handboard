package com.handboard.launcher.board

/** Pure half-cell grid maths, snap index, drop side and zone clamp. */
object BoardHalfStep {
    /** A half-cell rectangle in pixel coordinates. */
    data class HalfRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /** The form factor used to choose the drop zone start. */
    enum class HalfFormFactor {
        PHONE,
        FOLDABLE,
        TABLET
    }

    /** Returns every full half-cell rectangle in the view, row by row. */
    fun calculateHalfStepCoordinates(widthPx: Int, heightPx: Int, cellPx: Int): List<HalfRect> {
        val half = cellPx / 2
        if (half <= 0 || widthPx <= 0 || heightPx <= 0) return emptyList()

        val rects = mutableListOf<HalfRect>()
        var y = 0
        while (y + half <= heightPx) {
            var x = 0
            while (x + half <= widthPx) {
                rects.add(HalfRect(x, y, x + half, y + half))
                x += half
            }
            y += half
        }
        return rects
    }

    /** Half-cell index for a pixel position relative to an origin. */
    fun snapIndex(px: Int, originPx: Int, cellPx: Int): Int {
        val half = cellPx / 2
        if (half <= 0) return 0
        return Math.floorDiv(px - originPx + half / 2, half)
    }

    /** True when the half index is the after side of its cell. */
    fun isAfter(halfIndex: Int): Boolean = Math.floorMod(halfIndex, 2) == 1

    /** Insertion index for a drop on the before or after side of a target. */
    fun insertIndex(targetIndex: Int, halfIndex: Int): Int =
        if (isAfter(halfIndex)) targetIndex + 1 else targetIndex

    /** Zone start for the form factor. */
    fun zoneStart(form: HalfFormFactor, railHalves: Int, hingeHalves: Int): Int =
        when (form) {
            HalfFormFactor.PHONE -> 0
            HalfFormFactor.FOLDABLE -> hingeHalves
            HalfFormFactor.TABLET -> railHalves
            else -> 0
        }

    /** Clamps a half index so a span stays inside the allowed zone. */
    fun clampToZone(index: Int, spanHalves: Int, zoneStart: Int, zoneEnd: Int): Int {
        if (zoneEnd - zoneStart < spanHalves) return zoneStart
        return index.coerceIn(zoneStart, zoneEnd - spanHalves)
    }
}

package com.handboard.launcher.board

import kotlin.math.pow

/** Lifecycle of the undo toast. */
enum class UndoToastPhase { HIDDEN, ENTERING, VISIBLE, DRAGGING, DISMISSING, REVERTING }

/** Timings in ms. */
object UndoToastTiming {
    const val ENTER_MS = 200L
    const val DISMISS_MS = 200L
    const val REVERT_MS = 300L
    const val TIMEOUT_MS = 3000L
}

/** One toast; numbers only, so a frame allocates nothing. */
data class UndoToastAnimState(
    val phase: UndoToastPhase,
    val progress: Float,
    val dragOffsetPx: Float,
    val shownAtMs: Long,
    val expiresAtMs: Long,
    val label: String,
    val focusReady: Boolean
)

/** A new toast starts entering at nowMs and expires after timeoutMs. */
fun createUndoToastState(label: String, nowMs: Long, timeoutMs: Long = UndoToastTiming.TIMEOUT_MS): UndoToastAnimState =
    UndoToastAnimState(UndoToastPhase.ENTERING, 0f, 0f, nowMs, nowMs + timeoutMs, label, false)

/** Moves the toast to nowMs: entrance, timeout, dismissal, revert settle and spring-back. */
fun stepUndoToastAnim(state: UndoToastAnimState, nowMs: Long, dtMs: Long): UndoToastAnimState =
    when (state.phase) {
        UndoToastPhase.HIDDEN, UndoToastPhase.DRAGGING -> state
        UndoToastPhase.ENTERING -> {
            val p = ((nowMs - state.shownAtMs).toFloat() / UndoToastTiming.ENTER_MS).coerceIn(0f, 1f)
            if (p >= 1f) state.copy(phase = UndoToastPhase.VISIBLE, progress = 1f, focusReady = true)
            else state.copy(progress = p)
        }
        UndoToastPhase.VISIBLE ->
            if (nowMs >= state.expiresAtMs) state.copy(phase = UndoToastPhase.DISMISSING, progress = 0f, dragOffsetPx = 0f)
            else state.copy(progress = 1f, dragOffsetPx = springBack(state.dragOffsetPx, dtMs))
        UndoToastPhase.DISMISSING -> {
            val p = ((nowMs - state.expiresAtMs).toFloat() / UndoToastTiming.DISMISS_MS).coerceIn(0f, 1f)
            if (p >= 1f) state.copy(phase = UndoToastPhase.HIDDEN, progress = 0f)
            else state.copy(progress = p)
        }
        UndoToastPhase.REVERTING -> {
            val p = ((nowMs - state.shownAtMs).toFloat() / UndoToastTiming.REVERT_MS).coerceIn(0f, 1f)
            if (p >= 1f) state.copy(phase = UndoToastPhase.HIDDEN, progress = 0f, focusReady = false)
            else state.copy(progress = p)
        }
    }

/** Finger tracking: adds the vertical movement; upward is negative. */
fun onUndoToastDrag(state: UndoToastAnimState, deltaYPx: Float): UndoToastAnimState =
    when (state.phase) {
        UndoToastPhase.HIDDEN, UndoToastPhase.DISMISSING, UndoToastPhase.REVERTING -> state
        else -> state.copy(phase = UndoToastPhase.DRAGGING, dragOffsetPx = state.dragOffsetPx + deltaYPx)
    }

/** Undo when the upward drag reaches the threshold; otherwise the toast springs back. */
fun resolveUndoToastSwipeUp(state: UndoToastAnimState, thresholdPx: Float, nowMs: Long): Pair<UndoToastAnimState, Boolean> {
    if (state.phase != UndoToastPhase.DRAGGING) return state to false
    return if (-state.dragOffsetPx >= thresholdPx) startRevert(state, nowMs) to true
    else state.copy(phase = UndoToastPhase.VISIBLE, progress = 1f, focusReady = true) to false
}

/** A tap starts the revert while the toast is shown. */
fun triggerUndoToastTap(state: UndoToastAnimState, nowMs: Long): UndoToastAnimState =
    when (state.phase) {
        UndoToastPhase.ENTERING, UndoToastPhase.VISIBLE, UndoToastPhase.DRAGGING -> startRevert(state, nowMs)
        else -> state
    }

private fun startRevert(state: UndoToastAnimState, nowMs: Long): UndoToastAnimState =
    state.copy(phase = UndoToastPhase.REVERTING, progress = 0f, dragOffsetPx = 0f, shownAtMs = nowMs, focusReady = false)

private fun springBack(offset: Float, dtMs: Long): Float =
    if (dtMs >= UndoToastTiming.ENTER_MS) 0f else offset * (1f - dtMs.toFloat() / UndoToastTiming.ENTER_MS)

/** The three form factors. */
enum class BoardFormFactor { PHONE, FOLDABLE, TABLET }

/** Container and action rectangles, in px. */
data class UndoToastGeometry(
    val containerLeft: Float,
    val containerTop: Float,
    val containerRight: Float,
    val containerBottom: Float,
    val actionLeft: Float,
    val actionTop: Float,
    val actionRight: Float,
    val actionBottom: Float
)

/** Rectangles for one form factor. The active leaf of a foldable is the right one. */
fun computeUndoToastGeometry(
    viewWidthPx: Int,
    viewHeightPx: Int,
    dockTopPx: Float,
    railRightPx: Float,
    hingeLeftPx: Float,
    hingeRightPx: Float,
    density: Float,
    fontScale: Float,
    formFactor: BoardFormFactor
): UndoToastGeometry {
    val margin = 16f * density
    val gap = 8f * density
    val fs = fontScale.coerceAtLeast(1f)
    val height = maxOf(56f * density, 24f * density * fs + 24f * density)
    val right = viewWidthPx - margin
    val bottom = if (formFactor == BoardFormFactor.TABLET) viewHeightPx - margin else dockTopPx - gap
    val top = bottom - height
    val left = when (formFactor) {
        BoardFormFactor.PHONE -> margin
        BoardFormFactor.FOLDABLE -> hingeRightPx + margin
        BoardFormFactor.TABLET -> maxOf(railRightPx + margin, right - 420f * density)
    }
    val actionRight = right - gap
    val actionLeft = actionRight - 88f * density
    val actionHeight = maxOf(48f * density, height - gap)
    val actionTop = top + (height - actionHeight) / 2f
    return UndoToastGeometry(left, top, right, bottom, actionLeft, actionTop, actionRight, actionTop + actionHeight)
}

/** WCAG contrast ratio of two ARGB colours (1.0 to 21.0). */
fun contrastRatio(a: Int, b: Int): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}

private fun luminance(argb: Int): Double {
    fun lin(shift: Int): Double {
        val c = ((argb shr shift) and 0xFF) / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * lin(16) + 0.7152 * lin(8) + 0.0722 * lin(0)
}

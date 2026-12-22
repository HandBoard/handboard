package com.handboard.launcher.board

/**
 * The one touch-target floor for every control: a tap area is at least
 * [MIN_TARGET_DP] wide and high, whatever the drawn size of the control is.
 * Pure values, no Android types, so the rule is unit-testable.
 */
object BoardA11yTargets {
    /** Smallest allowed touch target edge, in dp. */
    const val MIN_TARGET_DP = 48f

    /** The floor in pixels for a display [density]. */
    fun minPx(density: Float): Float = MIN_TARGET_DP * density

    /** [sizePx] grown to the floor when it is smaller; never shrinks a target. */
    fun atLeast(sizePx: Float, density: Float): Float = maxOf(sizePx, minPx(density))
}

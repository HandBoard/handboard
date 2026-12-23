package com.handboard.launcher.board

import kotlin.math.abs

/** How home pages move while they turn: effect transforms and spring speed. Pure; no Android imports. */
object BoardPageFx {
    const val FX_KEY = "set:scrollFx"
    const val SPEED_KEY = "set:scrollSpeed"
    const val STILL_KEY = "set:still"
    const val FX_ROW = "Scroll effect"
    const val SPEED_ROW = "Scroll speed"
    const val MIN_LEVEL = 1
    const val MAX_LEVEL = 10
    const val DEFAULT_LEVEL = 5
    const val MIN_RATE = 0.5f
    const val MAX_RATE = 2f
    const val ZOOM_SHRINK = 0.2f
    const val STACK_SHRINK = 0.15f
    const val CAROUSEL_SHIFT = 0.8f
    const val CUBE_SINK = 0.2f
    const val WAVE_LIFT = 0.05f

    /** Time factor per level 1..10; level 5 is exactly today's spring. */
    private val RATES = floatArrayOf(0.5f, 0.625f, 0.75f, 0.875f, 1f, 1.2f, 1.4f, 1.6f, 1.8f, 2f)

    enum class Effect(val label: String) {
        STANDARD("Standard"), ZOOM("Zoom"), CUBE_IN("Cube in"), CUBE_OUT("Cube out"), STACK("Stack"),
        CAROUSEL("Carousel"), FLIP("Flip"), WAVE("Wave"), FADE("Fade")
    }

    /** One page's transform; reused every frame, never allocated in onDraw. Pivot is page-local. */
    class Pose {
        var tx = 0f
        var ty = 0f
        var sx = 1f
        var sy = 1f
        var px = 0f
        var py = 0f
        var alpha = 1f
        fun reset(): Pose { tx = 0f; ty = 0f; sx = 1f; sy = 1f; px = 0f; py = 0f; alpha = 1f; return this }
    }

    /** Choices of "Scroll effect", in row order. */
    fun effects(): List<Pair<String, String>> = Effect.values().map { it.label to it.label }

    /** Saved text, trimmed, any case; anything else is STANDARD (today's slide). */
    fun effect(saved: Any?): Effect {
        val s = (saved as? String)?.trim() ?: return Effect.STANDARD
        return Effect.values().firstOrNull { it.label.equals(s, ignoreCase = true) } ?: Effect.STANDARD
    }

    /** Reduce motion always wins: a plain slide. */
    fun forDraw(fx: Effect, still: Boolean): Effect = if (still) Effect.STANDARD else fx

    fun fromPrefs(all: Map<String, *>): Effect =
        forDraw(effect(all[FX_KEY]), BoardDockRules.flag(all[STILL_KEY], false))

    /** Saved speed level; missing or odd gives DEFAULT_LEVEL, numbers are clamped to 1..10. */
    fun level(saved: Any?): Int {
        val n = when (saved) {
            is Number -> saved.toInt()
            is String -> saved.trim().toIntOrNull()
            else -> null
        } ?: return DEFAULT_LEVEL
        return n.coerceIn(MIN_LEVEL, MAX_LEVEL)
    }

    fun rate(level: Int): Float = RATES[level.coerceIn(MIN_LEVEL, MAX_LEVEL) - MIN_LEVEL]

    fun time(level: Int, t: Float): Float = t * rate(level)

    fun fling(level: Int, speed: Float): Float = speed / rate(level)

    /** The real page spring at this speed level; level 5 equals BoardPaging.spring exactly. */
    fun spring(from: Float, speed: Float, t: Float, level: Int): Float =
        BoardPaging.spring(from, fling(level, speed), time(level, t))

    /**
     * Pose of a page that is p pages away from rest (-1 = one page left, +1 = one page right).
     * p is clamped to -1..1. p = 0 is identity; |p| = 1 is hidden. Writes into out and returns it.
     */
    fun pose(fx: Effect, p: Float, w: Float, h: Float, out: Pose): Pose {
        out.reset()
        val q = p.coerceIn(-1f, 1f)
        val a = abs(q)
        out.px = w / 2f
        out.py = h / 2f
        if (a == 0f) return out
        when (fx) {
            Effect.STANDARD -> out.tx = q * w
            Effect.ZOOM -> { out.tx = q * w; out.sx = 1f - ZOOM_SHRINK * a; out.sy = out.sx }
            Effect.CUBE_IN -> { out.tx = q * w; out.sx = 1f - a; out.sy = 1f - CUBE_SINK * a; out.px = if (q > 0f) 0f else w }
            Effect.CUBE_OUT -> { out.tx = q * w; out.sx = 1f - a; out.px = if (q > 0f) 0f else w }
            Effect.STACK -> if (q < 0f) out.tx = q * w else { out.sx = 1f - STACK_SHRINK * a; out.sy = out.sx; out.alpha = 1f - a }
            Effect.CAROUSEL -> { out.tx = q * w * CAROUSEL_SHIFT; out.sx = 1f - ZOOM_SHRINK * a; out.sy = out.sx; out.alpha = 1f - a }
            Effect.FLIP -> { out.sx = abs(1f - 2f * a); out.alpha = if (a < 0.5f) 1f else 0f }
            Effect.WAVE -> { out.tx = q * w; out.ty = -WAVE_LIFT * h * 4f * a * (1f - a) }
            Effect.FADE -> out.alpha = 1f - a
        }
        return out
    }

    /** True when nothing of the page can be seen: skip drawing it. */
    fun hidden(pose: Pose, w: Float): Boolean = pose.alpha <= 0f || abs(pose.tx) >= w

    fun alphaByte(alpha: Float): Int = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
}

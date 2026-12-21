package com.handboard.launcher.board

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator

/**
 * Board's "grow" open/close for windows (folders, index, settings), per the design spec:
 * a gentle spring-like overshoot on open (620ms) and a shrink on close (420ms), both instant
 * when Reduce motion is on.
 */
object BoardAnim {
    private fun reduce(ctx: Context) = ctx.getSharedPreferences("board", Context.MODE_PRIVATE).getBoolean("set:still", false)

    fun growIn(v: View) {
        if (reduce(v.context)) return
        v.alpha = 0f; v.scaleX = 0.90f; v.scaleY = 0.90f
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(620)
            .setInterpolator(OvershootInterpolator(0.9f)).start()
    }

    fun growOut(scrim: ViewGroup, onEnd: () -> Unit) {
        if (reduce(scrim.context)) { onEnd(); return }
        val v = (scrim.getChildAt(0) ?: scrim)
        v.animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setDuration(420).withEndAction(onEnd).start()
    }
}

/** Interruptible folder/tile spring: 1 = folder, 0 = tile. Numbers only, so a frame allocates nothing. */
class BoardTidySpring {
    var value = 0f
        private set
    var running = false
        private set
    private var from = 0f
    private var fromSpeed = 0f
    private var speed = 0f
    private var target = 0f
    private var startMs = 0L

    /** Starts at rest. */
    fun start(from: Float, to: Float, nowMs: Long) {
        value = from
        speed = 0f
        aim(to, nowMs)
    }

    /** Turns round in mid-flight, keeping place and speed. */
    fun retarget(to: Float, nowMs: Long) {
        step(nowMs)
        aim(to, nowMs)
    }

    private fun aim(to: Float, nowMs: Long) {
        from = value
        fromSpeed = speed
        target = to
        startMs = nowMs
        running = true
    }

    /** Moves to nowMs; true while another frame is needed. */
    fun step(nowMs: Long): Boolean {
        if (!running) return false
        val ms = (nowMs - startMs).coerceAtLeast(0L)
        if (ms >= DURATION_MS) {
            value = target
            speed = 0f
            running = false
            return false
        }
        val t = ms / 1000f
        val d = from - target
        val c = fromSpeed + RATE * d
        val e = kotlin.math.exp(-RATE * t)
        value = (target + (d + c * t) * e).coerceIn(0f, 1f)
        speed = (c - RATE * (d + c * t)) * e
        return true
    }

    companion object {
        const val DURATION_MS = 300L
        private const val RATE = 30f
    }
}

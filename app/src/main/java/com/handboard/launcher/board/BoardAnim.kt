package com.handboard.launcher.board

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator

/**
 * Board's "grow" open/close for windows (folders, index, settings), per the design review:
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

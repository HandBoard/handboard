package com.handboard.launcher.board

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

/** The bar of edit mode, at the bottom over the dock: how many tiles are selected and what can be done with them. */
class BoardEditBar(private val act: Activity, private val root: FrameLayout) {
    private val d = act.resources.displayMetrics.density
    private fun dpi(v: Number) = (v.toFloat() * d).toInt()
    private val font = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private var bar: BoardFlowRow? = null

    fun hide() { bar?.let { root.removeView(it) }; bar = null }

    fun show(count: Int, canFolder: Boolean, canUndo: Boolean, bottom: Int, onMove: () -> Unit, onFolder: () -> Unit, onUndo: () -> Unit, onDone: () -> Unit) {
        val b = bar ?: BoardFlowRow(act).also {
            it.background = BoardKitArt.window(d) ?: GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
            it.setPadding(dpi(12), dpi(4), dpi(12), dpi(12)); it.isClickable = true
            root.addView(it, FrameLayout.LayoutParams(minOf(root.width - dpi(16), dpi(560)), ViewGroup.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; bottomMargin = bottom + dpi(8) })
            bar = it
        }
        b.removeAllViews()
        b.addView(text(if (count == 0) "Tap apps to select" else "$count selected").apply { minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE })
        if (count > 0) b.addView(button("Move here", false, onMove))
        if (canFolder) b.addView(button("New folder", false, onFolder))
        if (canUndo) b.addView(button("Undo", false, onUndo))
        b.addView(button("Done", true, onDone))
    }

    private fun text(s: String) = TextView(act).apply { text = s; typeface = font; textSize = 14f; setTextColor(BoardTheme.ink); gravity = Gravity.CENTER_VERTICAL }

    private fun button(label: String, strong: Boolean, onClick: () -> Unit) = text(label).apply {
        gravity = Gravity.CENTER; contentDescription = label
        minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); minimumWidth = dpi(BoardA11yTargets.MIN_TARGET_DP); setPadding(dpi(12), dpi(6), dpi(12), dpi(6))
        setTextColor(BoardKitArt.buttonInk(strong) ?: if (strong) BoardTheme.paper else BoardTheme.ink)
        background = BoardKitArt.button(d, strong) ?: GradientDrawable().apply { setColor(if (strong) BoardTheme.ink else BoardTheme.case); setStroke(dpi(2), Color.BLACK) }
        setOnClickListener { onClick() }
    }
}

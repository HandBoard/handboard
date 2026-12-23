package com.handboard.launcher.board

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Asks before something of another app comes to the home: its picture, its name, Add or Cancel. */
class BoardPinWindow(private val act: Activity, private val root: FrameLayout) {
    private val d = act.resources.displayMetrics.density
    private fun dpi(v: Number) = (v.toFloat() * d).toInt()
    private val font = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private var overlay: View? = null
    private var cancelled: () -> Unit = {}
    val isOpen get() = overlay != null

    private fun close() { overlay?.let { root.removeView(it) }; overlay = null }
    /** Closing it any other way than with Add is a no. */
    fun hide() { if (!isOpen) return; close(); cancelled() }

    fun show(name: String, preview: Drawable?, onAdd: () -> Unit, onCancel: () -> Unit) {
        close(); cancelled = onCancel
        val scrim = FrameLayout(act).apply { setBackgroundColor(BoardTheme.scrim); setOnClickListener { hide() } }
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dpi(18), dpi(14), dpi(21), dpi(17)); setOnClickListener {}
            background = BoardKitArt.window(d) ?: GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        card.addView(text(BoardPinRequests.TITLE, 17f))
        card.addView(ImageView(act).apply { setImageDrawable(preview); scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = true; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO },
            LinearLayout.LayoutParams(dpi(160), dpi(96)).apply { topMargin = dpi(14) })
        card.addView(text(name, 15f).apply { gravity = Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, wide().apply { topMargin = dpi(8) })
        val foot = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
        foot.addView(button(BoardPinRequests.CANCEL_LABEL, false) { hide() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        foot.addView(button(BoardPinRequests.ADD_LABEL, true) { close(); onAdd() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dpi(8) })
        card.addView(foot, wide().apply { topMargin = dpi(16) })
        scrim.addView(card, FrameLayout.LayoutParams(minOf(root.width.takeIf { it > 0 } ?: dpi(360), dpi(420)) - dpi(32), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim; BoardAnim.growIn(card)
    }

    private fun wide() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun text(s: String, size: Float) = TextView(act).apply { text = s; typeface = font; textSize = size; setTextColor(BoardTheme.ink) }
    private fun button(s: String, strong: Boolean, onClick: () -> Unit) = text(s, 14f).apply {
        gravity = Gravity.CENTER; minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); setPadding(dpi(10), dpi(6), dpi(10), dpi(6))
        setTextColor(BoardKitArt.buttonInk(strong) ?: if (strong) BoardTheme.paper else BoardTheme.ink)
        background = BoardKitArt.button(d, strong) ?: GradientDrawable().apply { setColor(if (strong) BoardTheme.ink else BoardTheme.case); setStroke(dpi(2), Color.BLACK) }
        setOnClickListener { onClick() }
    }
}

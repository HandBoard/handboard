package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** The Change icon window: every drawn icon as a tile, in the look of the theme, and the way back to the original. */
class BoardIconPicker(private val act: Activity, private val root: FrameLayout) {
    private val d = act.resources.displayMetrics.density
    private fun dpi(v: Number) = (v.toFloat() * d).toInt()
    private val font = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private var overlay: View? = null
    val isOpen get() = overlay != null

    fun hide() { overlay?.let { root.removeView(it) }; overlay = null }

    /** [onPick] gets the name of the icon, or an empty text for the original one. */
    fun show(app: String, chosen: String?, onPick: (String) -> Unit) {
        hide()
        val scrim = FrameLayout(act).apply { setBackgroundColor(BoardTheme.scrim); setOnClickListener { hide() } }
        val win = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(14), dpi(12), dpi(17), dpi(15)); setOnClickListener {}
            background = BoardKitArt.window(d) ?: GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        win.addView(label("Icon for $app", 17f))
        val icons = BoardFlowRow(act)
        for (name in BoardArtData.APPS.keys.sorted()) icons.addView(Tile(name, name == chosen) { hide(); onPick(name) })
        win.addView(ScrollView(act).apply { addView(icons) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val foot = BoardFlowRow(act)
        foot.addView(button("Original icon", true) { hide(); onPick("") }); foot.addView(button("Cancel", false) { hide() })
        win.addView(foot, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        scrim.addView(win, FrameLayout.LayoutParams(minOf(root.width - dpi(24), dpi(560)), minOf((root.height * .8f).toInt(), dpi(680))).apply { gravity = Gravity.CENTER })
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
    }

    private fun label(s: String, size: Float) = TextView(act).apply { text = s; typeface = font; textSize = size; setTextColor(BoardTheme.ink) }

    private fun button(s: String, strong: Boolean, onClick: () -> Unit) = label(s, 14f).apply {
        gravity = Gravity.CENTER; minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); setPadding(dpi(14), dpi(6), dpi(14), dpi(6))
        setTextColor(BoardKitArt.buttonInk(strong) ?: if (strong) BoardTheme.paper else BoardTheme.ink)
        background = BoardKitArt.button(d, strong) ?: GradientDrawable().apply { setColor(if (strong) BoardTheme.ink else BoardTheme.case); setStroke(dpi(2), Color.BLACK) }
        setOnClickListener { onClick() }
    }

    /** One icon as it will look on the home screen, with its name below. */
    @SuppressLint("ViewConstructor")
    private inner class Tile(private val icon: String, private val on: Boolean, onClick: () -> Unit) : View(act) {
        private val txt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textAlign = android.graphics.Paint.Align.CENTER }
        private val mark = android.graphics.Paint().apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 3 * d }
        init { contentDescription = "$icon glyph"; isFocusable = true; setOnClickListener { onClick() } }
        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(dpi(68), dpi(82))
        override fun onDraw(c: Canvas) {
            val s = 48 * d; val l = (width - s) / 2; val t = 6 * d
            BoardArt.drawGlyphTile(c, icon, l, t, s, s)
            if (on) { mark.color = BoardTheme.rubric; c.drawRect(l - 2 * d, t - 2 * d, l + s + 2 * d, t + s + 2 * d, mark) }
            txt.color = BoardTheme.ink; txt.textSize = 11 * d
            while (txt.measureText(icon) > width && txt.textSize > 6 * d) txt.textSize -= d / 2
            c.drawText(icon, width / 2f, t + s + 15 * d, txt)
        }
    }
}

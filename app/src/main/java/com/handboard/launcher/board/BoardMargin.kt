package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** The Board "Margin": a left panel that hosts real app widgets, revealed by swiping right from page 0. */
class BoardMargin(
    private val act: Activity,
    private val root: FrameLayout,
    private val awm: AppWidgetManager,
    private val host: AppWidgetHost
) {
    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d)
    private val uiFont = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private var overlay: View? = null
    private var stack: LinearLayout? = null
    val isOpen get() = overlay != null

    var widgetIds: () -> List<Int> = { emptyList() }
    var onAddWidget: () -> Unit = {}
    var onRemoveWidget: (Int) -> Unit = {}

    fun show() {
        hide()
        val scrim = FrameLayout(act); scrim.setBackgroundColor(BoardTheme.scrim); scrim.setOnClickListener { hide() }
        val win = LinearLayout(act); win.orientation = LinearLayout.VERTICAL; win.setOnClickListener {}
        win.background = BoardKitArt.window(d) ?: android.graphics.drawable.LayerDrawable(arrayOf(
            android.graphics.drawable.GradientDrawable().apply { setColor(Color.BLACK) },
            android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dp(2).toInt(), Color.BLACK) }
        )).apply { setLayerInset(0, dp(3).toInt(), dp(3).toInt(), 0, 0); setLayerInset(1, 0, 0, dp(3).toInt(), dp(3).toInt()) }
        win.setPadding(0, 0, dp(3).toInt(), dp(3).toInt())
        // wide enough for real app widgets (most declare 250-320dp+ min width)
        val w = (root.width * 0.52f).toInt().coerceIn(dp(360).toInt(), dp(560).toInt())
        val lp = FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.MATCH_PARENT)
        lp.gravity = Gravity.START; lp.topMargin = dp(28).toInt(); lp.bottomMargin = dp(40).toInt(); lp.leftMargin = dp(12).toInt()
        win.layoutParams = lp

        win.addView(TitleBar(act, "Widgets") { hide() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28).toInt()))

        val scroll = ScrollView(act); scroll.isFillViewport = true
        val col = LinearLayout(act); col.orientation = LinearLayout.VERTICAL; col.setPadding(dp(12).toInt(), dp(12).toInt(), dp(12).toInt(), dp(12).toInt())
        stack = col
        scroll.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        win.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // "Add widget" action
        val add = TextView(act).apply {
            text = "+  Add widget"; typeface = uiFont; textSize = 15f; setTextColor(BoardTheme.ink); gravity = Gravity.CENTER
            setPadding(0, dp(12).toInt(), 0, dp(12).toInt())
            background = BoardKitArt.button(d, false) ?: android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.case); setStroke(dp(2).toInt(), Color.BLACK) }
            setOnClickListener { onAddWidget() }
        }
        win.addView(add, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
        refresh()
    }

    fun refresh() {
        val col = stack ?: return
        col.removeAllViews()
        val ids = widgetIds()
        if (ids.isEmpty()) {
            col.addView(TextView(act).apply {
                text = "No widgets yet.\nTap Add widget below."; typeface = uiFont; textSize = 13f
                setTextColor(BoardTheme.lo); gravity = Gravity.CENTER; setPadding(0, dp(40).toInt(), 0, 0)
            })
            return
        }
        for (id in ids) {
            val info = awm.getAppWidgetInfo(id) ?: continue
            val hostView = runCatching { host.createView(act.applicationContext, id, info) }.getOrNull() ?: continue
            val minH = info.minHeight.coerceAtLeast(dp(80).toInt())
            val wlp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, minH).apply { bottomMargin = dp(10).toInt() }
            hostView.layoutParams = wlp
            hostView.setOnLongClickListener {
                it.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); onRemoveWidget(id); true
            }
            // Board window frame: title bar (app label + close box) + bevel + hard offset shadow,
            // drawn around every hosted widget so third-party widgets look like Board (design spec).
            val label = runCatching { info.loadLabel(act.packageManager) }.getOrNull()?.toString() ?: "Widget"
            val card = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                background = BoardKitArt.window(d) ?: android.graphics.drawable.LayerDrawable(arrayOf(
                    android.graphics.drawable.GradientDrawable().apply { setColor(Color.BLACK) },
                    android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dp(2).toInt(), Color.BLACK) }
                )).apply { setLayerInset(0, dp(3).toInt(), dp(3).toInt(), 0, 0); setLayerInset(1, 0, 0, dp(3).toInt(), dp(3).toInt()) }
                setPadding(0, 0, dp(3).toInt(), dp(3).toInt())
            }
            val bar = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(BoardTheme.case); setPadding(dp(10).toInt(), dp(4).toInt(), dp(6).toInt(), dp(4).toInt())
            }
            bar.addView(TextView(act).apply { text = label; typeface = uiFont; textSize = 12f; setTextColor(BoardTheme.ink); maxLines = 1 },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            bar.addView(TextView(act).apply {
                text = "×"; typeface = uiFont; textSize = 16f; setTextColor(BoardTheme.lo)
                setPadding(dp(10).toInt(), 0, dp(6).toInt(), 0)
                setOnClickListener { performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); onRemoveWidget(id) }
            })
            card.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(26).toInt()))
            card.addView(View(act).apply { setBackgroundColor(Color.BLACK) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2).toInt()))
            card.addView(hostView)
            col.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12).toInt() })
        }
    }

    fun hide() { overlay?.let { root.removeView(it) }; overlay = null; stack = null }

    @SuppressLint("ViewConstructor")
    inner class TitleBar(ctx: android.content.Context, val title: String, val onClose: () -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER }
        private val closeRect = RectF()
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            tp.textSize = dp(13)
            if (BoardKitArt.titleBar(c, w, h, d, title, tp, closeRect)) return
            p.style = Paint.Style.FILL; p.color = BoardTheme.case; c.drawRect(0f, 0f, w, h, p)
            p.color = Color.BLACK; p.strokeWidth = 1f; c.drawLine(0f, h - .5f, w, h - .5f, p)
            val s = dp(14); val cy = (h - s) / 2; closeRect.set(dp(10), cy, dp(10) + s, cy + s)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2f; c.drawRect(closeRect, p); p.style = Paint.Style.FILL
            tp.color = BoardTheme.ink; tp.textSize = dp(13); val tw = tp.measureText(title)
            c.drawText(title, w / 2, h / 2 + dp(4), tp)
            stripes(c, dp(10) + s + dp(10), w / 2 - tw / 2 - dp(10), h); stripes(c, w / 2 + tw / 2 + dp(10), w - dp(10), h)
        }
        private fun stripes(c: Canvas, x0: Float, x1: Float, h: Float) {
            if (x1 <= x0) return; p.color = Color.BLACK; p.strokeWidth = 1f
            var y = h * 0.3f; while (y <= h * 0.7f) { c.drawLine(x0, y, x1, y, p); y += 2f }
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP && closeRect.contains(e.x, e.y)) onClose(); return true
        }
    }
}

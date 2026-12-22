package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.max

/** Board folder window: a small cream window that grows from the folder, with an editable name and its apps. */
class BoardFolder(private val act: Activity, private val root: FrameLayout) {

    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d)
    private val uiFont = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private val case get() = BoardTheme.case
    private val ink get() = BoardTheme.ink
    private var overlay: View? = null
    var onChanged: () -> Unit = {}
    var onRenameRequest: (FolderItem) -> Unit = {}
    val isOpen get() = overlay != null

    fun show(folder: FolderItem) {
        hide()
        val scrim = FrameLayout(act)
        scrim.setBackgroundColor(BoardTheme.scrim)
        scrim.setOnClickListener { hide() }

        val win = LinearLayout(act)
        win.orientation = LinearLayout.VERTICAL
        win.setOnClickListener { }
        val cols = max(2, min(folder.apps.size, 4))
        val lp = FrameLayout.LayoutParams(dp(96).toInt() * cols + dp(24).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.CENTER
        win.layoutParams = lp
        win.background = BoardKitArt.window(d) ?: android.graphics.drawable.LayerDrawable(arrayOf(
            android.graphics.drawable.GradientDrawable().apply { setColor(Color.BLACK) },
            android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dp(2).toInt(), Color.BLACK) }
        )).apply { setLayerInset(0, dp(3).toInt(), dp(3).toInt(), 0, 0); setLayerInset(1, 0, 0, dp(3).toInt(), dp(3).toInt()) }
        win.setPadding(0, 0, dp(3).toInt(), dp(3).toInt())

        // Board title bar: close box left, centered title flanked by stripe rules, 1px bottom divider.
        win.addView(FolderBar(act, folder.name, { hide() }, { onRenameRequest(folder) }), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28).toInt()))

        val scroll = ScrollView(act)
        val grid = Grid(act, folder, cols) { app -> app.launch(null); hide() }
        scroll.addView(grid, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        win.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
        BoardAnim.growIn(win)
    }

    fun hide() { val o = overlay ?: return; overlay = null; BoardAnim.growOut(o as android.view.ViewGroup) { root.removeView(o) } }

    private fun min(a: Int, b: Int) = if (a < b) a else b

    @SuppressLint("ViewConstructor")
    inner class FolderBar(ctx: android.content.Context, val title: String, val onClose: () -> Unit, val onTitle: () -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER; color = ink }
        private val closeRect = RectF()
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            tp.textSize = dp(13)
            if (BoardKitArt.titleBar(c, w, h, d, title, tp, closeRect)) return
            p.style = Paint.Style.FILL; p.color = case; c.drawRect(0f, 0f, w, h, p)
            p.color = Color.BLACK; p.strokeWidth = 1f; c.drawLine(0f, h - .5f, w, h - .5f, p)
            val s = dp(14); val cy = (h - s) / 2
            closeRect.set(dp(10), cy, dp(10) + s, cy + s)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2f; c.drawRect(closeRect, p); p.style = Paint.Style.FILL
            tp.textSize = dp(13); val tw = tp.measureText(title)
            c.drawText(title, w / 2, h / 2 + dp(4), tp)
            stripes(c, dp(10) + s + dp(10), w / 2 - tw / 2 - dp(10), h)
            stripes(c, w / 2 + tw / 2 + dp(10), w - dp(10), h)
        }
        private fun stripes(c: Canvas, x0: Float, x1: Float, h: Float) {
            if (x1 <= x0) return; p.color = Color.BLACK; p.strokeWidth = 1f
            var y = h * 0.3f; while (y <= h * 0.7f) { c.drawLine(x0, y, x1, y, p); y += 2f }
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP) { if (closeRect.contains(e.x, e.y)) onClose() else onTitle() }
            return true
        }
    }

    @SuppressLint("ViewConstructor")
    inner class Grid(ctx: android.content.Context, val folder: FolderItem, val cols: Int, val onLaunch: (BoardApp) -> Unit) : View(ctx) {
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER; color = ink }
        private val cellW = dp(96); private val tile = dp(56); private val cellH = dp(92)
        private val hitRects = ArrayList<Pair<RectF, BoardApp>>()
        private val a11y = BoardTileA11y(this, { hitRects }) { app -> onLaunch(app) }
        init { androidx.core.view.ViewCompat.setAccessibilityDelegate(this, a11y) }
        override fun dispatchHoverEvent(e: MotionEvent): Boolean = a11y.dispatchHoverEvent(e) || super.dispatchHoverEvent(e)
        override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean = a11y.dispatchKeyEvent(e) || super.dispatchKeyEvent(e)
        override fun onMeasure(w: Int, h: Int) {
            val rows = (folder.apps.size + cols - 1) / cols
            setMeasuredDimension(MeasureSpec.getSize(w), rows * cellH.toInt() + dp(12).toInt())
        }
        override fun onDraw(c: Canvas) {
            hitRects.clear()
            val pad = (width - cols * cellW) / 2
            folder.apps.forEachIndexed { i, app ->
                val cx = pad + (i % cols) * cellW + cellW / 2; val top = dp(6) + (i / cols) * cellH
                BoardArt.drawApp(c, app.label, app.pkg, app.icon, cx - tile / 2, top, tile, tile)
                txt.textSize = dp(12)
                c.drawText(app.label.take(12), cx, top + tile + dp(14), txt)
                hitRects.add(RectF(cx - cellW / 2, top, cx + cellW / 2, top + cellH) to app)
            }
            a11y.drawn()
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP) hitRects.firstOrNull { it.first.contains(e.x, e.y) }?.let { onLaunch(it.second) }
            return true
        }
    }
}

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
import android.widget.TextView
import kotlin.math.max

/** Board "Index": the all-apps window with a pixel search field and a grid of Board tiles. */
class BoardIndex(private val act: Activity, private val root: FrameLayout) {

    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d)
    private val uiFont = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private val case get() = BoardTheme.case
    private val ink get() = BoardTheme.ink
    private val paper get() = BoardTheme.paper
    private var overlay: View? = null
    private var all: List<BoardApp> = emptyList()
    private lateinit var grid: IndexGrid

    val isOpen get() = overlay != null
    private var title = "All Apps"
    private var tapAction: (BoardApp) -> Unit = { it.launch(null) }

    fun show(apps: List<BoardApp>, title: String = "All Apps", focusSearch: Boolean = false, onTap: (BoardApp) -> Unit = { it.launch(null) }) {
        if (overlay != null) return
        this.title = title; this.tapAction = onTap
        all = apps                                   // already in the order chosen in Settings, App drawer, Sort apps by

        val scrim = FrameLayout(act)
        scrim.setBackgroundColor(BoardTheme.scrim)
        scrim.setOnClickListener { hide() }

        val win = LinearLayout(act)
        win.orientation = LinearLayout.VERTICAL
        win.background = BoardKitArt.window(d, room = 0f) ?: rect(paper, dp(2))
        win.setOnClickListener { } // swallow
        val lp = FrameLayout.LayoutParams((root.width * 0.84f).toInt().coerceAtLeast(dp(360).toInt()),
            (root.height * 0.86f).toInt())
        lp.gravity = Gravity.CENTER
        win.layoutParams = lp

        // title bar: close box + pinstripes + centered "All Apps"
        win.addView(TitleBar(act) { hide() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28).toInt()))

        // search field: inset recessed field with a magnifier glyph
        val search = EditText(act)
        search.hint = "Search"
        search.typeface = uiFont; search.textSize = 18f; search.setTextColor(ink)
        search.setHintTextColor(BoardTheme.lo)
        search.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(BoardTheme.field); setStroke(dp(2).toInt(), Color.BLACK)
        }
        val mag = BoardArt.glyphBitmap("magnifying-glass", dp(18).toInt(), ink)
        search.setCompoundDrawablesWithIntrinsicBounds(android.graphics.drawable.BitmapDrawable(act.resources, mag), null, null, null)
        search.compoundDrawablePadding = dp(8).toInt()
        search.setPadding(dp(12).toInt(), dp(8).toInt(), dp(12).toInt(), dp(8).toInt())
        search.isSingleLine = true
        // MIN_TARGET_DP: expand search field touch target to 48 dp.
        val slp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, max(dp(BoardA11yTargets.MIN_TARGET_DP).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT))
        slp.setMargins(dp(12).toInt(), dp(12).toInt(), dp(12).toInt(), dp(6).toInt())
        win.addView(search, slp)
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { grid.filter(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        val scroll = ScrollView(act); scroll.isFillViewport = true
        grid = IndexGrid(act)
        grid.setApps(all)
        grid.onLaunch = { app -> hide(); tapAction(app) }
        scroll.addView(grid, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        win.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
        BoardAnim.growIn(win)
        if (focusSearch) search.post {
            search.requestFocus()
            (act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)?.showSoftInput(search, 0)
        }
    }

    fun hide() { val o = overlay ?: return; overlay = null; BoardAnim.growOut(o as android.view.ViewGroup) { root.removeView(o) } }

    private fun rect(color: Int, border: Float) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color); setStroke(border.toInt(), Color.BLACK)
    }

    /** Board window title bar: close box at left, pinstripes flanking a centered pixel title. */
    @SuppressLint("ViewConstructor")
    inner class TitleBar(ctx: android.content.Context, val onClose: () -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER; color = ink }
        private val closeRect = RectF()
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            tp.textSize = dp(13)
            if (BoardKitArt.titleBar(c, w, h, d, this@BoardIndex.title, tp, closeRect)) return
            p.style = Paint.Style.FILL; p.color = case; c.drawRect(0f, 0f, w, h, p)
            p.color = Color.BLACK; p.strokeWidth = 1f; c.drawLine(0f, h - .5f, w, h - .5f, p)
            val s = dp(14); val cy = (h - s) / 2
            closeRect.set(dp(10), cy, dp(10) + s, cy + s)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2f; c.drawRect(closeRect, p); p.style = Paint.Style.FILL
            tp.textSize = dp(13); val title = this@BoardIndex.title; val tw = tp.measureText(title)
            c.drawText(title, w / 2, h / 2 + dp(4), tp)
            stripes(c, dp(10) + s + dp(10), w / 2 - tw / 2 - dp(10), h)
            stripes(c, w / 2 + tw / 2 + dp(10), w - dp(10), h)
        }
        private fun stripes(c: Canvas, x0: Float, x1: Float, h: Float) {
            if (x1 <= x0) return
            p.color = Color.BLACK; p.strokeWidth = 1f
            var y = h * 0.3f; while (y <= h * 0.7f) { c.drawLine(x0, y, x1, y, p); y += 2f }
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP && closeRect.contains(e.x, e.y)) onClose()
            return true
        }
    }

    /** A grid of Board app tiles, crisp, with tap-to-launch and live filtering. */
    @SuppressLint("ViewConstructor")
    inner class IndexGrid(ctx: android.content.Context) : View(ctx) {
        private var apps: List<BoardApp> = emptyList()
        private var shown: List<BoardApp> = emptyList()
        var onLaunch: (BoardApp) -> Unit = {}
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER }
        private val cellW = dp(96); private val tile = dp(56); private val cellH = dp(92)
        private var cols = 1
        private val hitRects = ArrayList<Pair<RectF, BoardApp>>()
        private val a11y = BoardTileA11y(this, { hitRects }) { app -> onLaunch(app) }
        init { androidx.core.view.ViewCompat.setAccessibilityDelegate(this, a11y) }
        override fun dispatchHoverEvent(e: MotionEvent): Boolean = a11y.dispatchHoverEvent(e) || super.dispatchHoverEvent(e)
        override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean = a11y.dispatchKeyEvent(e) || super.dispatchKeyEvent(e)

        fun setApps(list: List<BoardApp>) { apps = list; shown = list; requestLayout(); invalidate() }
        fun filter(q: String) {
            shown = if (q.isBlank()) apps else apps.filter { it.label.contains(q, true) }
            requestLayout(); invalidate()
        }

        override fun onMeasure(w: Int, h: Int) {
            val width = MeasureSpec.getSize(w)
            cols = max(1, (width / cellW).toInt())
            val rows = (shown.size + cols - 1) / cols
            setMeasuredDimension(width, max(dp(10).toInt(), rows * cellH.toInt() + dp(12).toInt()))
        }

        override fun onDraw(canvas: Canvas) {
            hitRects.clear()
            val width = width; val pad = (width - cols * cellW) / 2
            shown.forEachIndexed { i, app ->
                val c = i % cols; val r = i / cols
                val cx = pad + c * cellW + cellW / 2
                val top = dp(6) + r * cellH
                val tl = cx - tile / 2
                BoardArt.drawApp(canvas, app.label, app.pkg, app.icon, tl, top, tile, tile)
                txt.textSize = dp(12); txt.color = ink
                wrap2(app.label, cellW - dp(8)).forEachIndexed { li, ln ->
                    canvas.drawText(ln, cx, top + tile + dp(14) + li * dp(13), txt)
                }
                hitRects.add(RectF(cx - cellW / 2, top, cx + cellW / 2, top + cellH) to app)
            }
            a11y.drawn()
        }

        private fun ellipsize(s: String, maxW: Float): String {
            if (txt.measureText(s) <= maxW) return s
            var t = s; while (t.isNotEmpty() && txt.measureText("$t…") > maxW) t = t.dropLast(1); return "$t…"
        }

        private fun wrap2(name: String, maxW: Float): List<String> {
            if (txt.measureText(name) <= maxW) return listOf(name)
            val words = name.split(" ")
            if (words.size >= 2) {
                var i = 1
                while (i < words.size && txt.measureText(words.subList(0, i + 1).joinToString(" ")) <= maxW) i++
                return listOf(ellipsize(words.subList(0, i).joinToString(" "), maxW),
                    ellipsize(words.subList(i, words.size).joinToString(" "), maxW))
            }
            return listOf(ellipsize(name, maxW))
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP)
                hitRects.firstOrNull { it.first.contains(e.x, e.y) }?.let { onLaunch(it.second); return true }
            return true
        }
    }
}

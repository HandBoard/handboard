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

    /** What the window shows (Settings, Folders). */
    var style: () -> BoardFolderStyle.Window = { BoardFolderStyle.Window() }
    /** The tile of the folder on the home, in root coordinates: the window grows out of it and goes back into it. */
    var tileOf: (FolderItem) -> RectF? = { null }
    private var window: View? = null
    private var folderShown: FolderItem? = null
    private var open = 0f                                 // 0 = in the tile, 1 = open
    private var mover: android.animation.ValueAnimator? = null

    /** The window between its tile and its place. */
    private fun place(p: Float, tile: RectF?) {
        open = p; val w = window ?: return
        (w.parent as? View)?.background?.alpha = (255 * p).toInt().coerceIn(0, 255)
        if (tile == null || w.width == 0) { val s = 0.9f + 0.1f * p; w.scaleX = s; w.scaleY = s; w.alpha = p; return }
        val from = tile.width() / w.width; val s = from + (1f - from) * p
        w.scaleX = s; w.scaleY = s; w.alpha = (p * 4f).coerceAtMost(1f)
        w.translationX = (tile.centerX() - (w.left + w.width / 2f)) * (1f - p); w.translationY = (tile.centerY() - (w.top + w.height / 2f)) * (1f - p)
    }
    /** Opens or closes from where the window is now, so it can turn round half way. */
    private fun move(to: Float, tile: RectF?, end: () -> Unit) {
        mover?.cancel()
        if (act.getSharedPreferences("board", android.content.Context.MODE_PRIVATE).getBoolean("set:still", false)) { place(to, tile); end(); return }
        mover = android.animation.ValueAnimator.ofFloat(open, to).apply {
            duration = (if (to > 0f) 320 else 220).toLong(); interpolator = android.view.animation.PathInterpolator(0.2f, 0.9f, 0.25f, 1f)
            addUpdateListener { place(it.animatedValue as Float, tile) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var off = false
                override fun onAnimationCancel(a: android.animation.Animator) { off = true }
                override fun onAnimationEnd(a: android.animation.Animator) { if (!off) end() }
            })
            start()
        }
    }

    fun show(folder: FolderItem) {
        drop()
        val look = style()
        val scrim = FrameLayout(act)
        scrim.setBackgroundColor(BoardTheme.scrim)
        scrim.setOnClickListener { hide() }

        val win = LinearLayout(act)
        win.orientation = LinearLayout.VERTICAL
        win.setOnClickListener { }
        val cell = dp(96) * max(1f, look.iconScale)
        val cols = BoardFolderStyle.columns(folder.apps.size, look.columns, ((root.width - dp(40)) / cell).toInt())
        val lp = FrameLayout.LayoutParams(cell.toInt() * cols + dp(24).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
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
        val grid = Grid(act, folder, cols, look) { app -> app.launch(null); if (look.closes) hide() }
        scroll.addView(grid, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        win.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim; window = win; folderShown = folder; open = 0f
        win.alpha = 0f
        win.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                v.removeOnLayoutChangeListener(this); if (overlay === scrim) { val tile = tileOf(folder); place(0f, tile); move(1f, tile) {} }
            }
        })
    }

    /** Takes the window away at once. */
    private fun drop() { mover?.cancel(); mover = null; closing?.let { root.removeView(it) }; closing = null; overlay?.let { root.removeView(it) }; overlay = null; window = null }
    private var closing: View? = null

    fun hide() {
        val o = overlay ?: return; overlay = null; closing = o
        o.isClickable = false
        move(0f, folderShown?.let { tileOf(it) }) { root.removeView(o); if (closing === o) { closing = null; window = null } }
    }

    @SuppressLint("ViewConstructor")
    inner class FolderBar(ctx: android.content.Context, val title: String, val onClose: () -> Unit, val onTitle: () -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER; color = ink }
        private val titleInk = BoardLookFeel.title(ink, BoardLookFeel.now.accent, case, ::contrastRatio)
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
            tp.color = titleInk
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
    inner class Grid(ctx: android.content.Context, val folder: FolderItem, val cols: Int, private val look: BoardFolderStyle.Window, val onLaunch: (BoardApp) -> Unit) : View(ctx) {
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER; color = ink }
        private val tile = dp(56) * look.iconScale; private val cellW = dp(96) * max(1f, look.iconScale)
        private val cellH = tile + (if (look.labels) dp(20) + dp(14) * look.labelScale else dp(18))
        private val hitRects = ArrayList<Pair<RectF, BoardApp>>()
        private val a11y = BoardTileA11y(this, { hitRects }) { app -> onLaunch(app) }
        init { androidx.core.view.ViewCompat.setAccessibilityDelegate(this, a11y) }
        /** The app at a place in this view. */
        fun appAt(x: Float, y: Float): BoardApp? = hitRects.firstOrNull { it.first.contains(x, y) }?.second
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
                if (look.labels) {
                    txt.textSize = BoardLookFeel.textSize(dp(12) * look.labelScale, BoardLookFeel.now.scale, dp(16)); txt.typeface = BoardHomeIconStyle.family(BoardLookFeel.now.font)?.let { Typeface.create(it, Typeface.NORMAL) } ?: uiFont; var name = app.label
                    while (name.length > 2 && txt.measureText(name) > cellW - dp(6)) name = name.dropLast(if (name.endsWith("…")) 2 else 1) + "…"
                    c.drawText(name, cx, top + tile + dp(2) + dp(12) * look.labelScale, txt)
                }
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

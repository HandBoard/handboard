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
    // ---- the drawer under the finger (BoardDrawerPull has the rules) ----
    private var win: View? = null
    private var list: ScrollView? = null
    private var at = 1f                             // 0 below the screen, 1 open
    private var settling = false
    private var settleFrom = 0f; private var settleTo = 1f; private var settleSpeed = 0f; private var settleStart = 0L
    private val still get() = act.getSharedPreferences("board", android.content.Context.MODE_PRIVATE).getBoolean("set:still", false)
    /** The way of the window from below the screen to its place. */
    fun pullWay() = root.height * 0.93f

    private fun place(p: Float) {
        at = p
        win?.translationY = (1f - p) * pullWay()
        val c = BoardTheme.scrim
        overlay?.setBackgroundColor(Color.argb(BoardDrawerPull.dim(p, Color.alpha(c)), Color.red(c), Color.green(c), Color.blue(c)))
    }

    /** Opens the drawer out of sight, for a finger that pulls it up. */
    fun pullStart(apps: List<BoardApp>) { if (overlay == null) { show(apps, grow = false); place(0f) } }
    fun pullTo(p: Float) { settling = false; place(p) }

    /** The finger let go: [upSpeed] in px per second. The drawer opens or falls back from where it is. */
    fun pullEnd(upSpeed: Float, wasOpen: Boolean) {
        val o = overlay ?: return
        val open = BoardDrawerPull.settle(at, upSpeed, dp(420), wasOpen)
        if (still) { if (open) place(1f) else drop(o); return }
        settleFrom = at; settleTo = if (open) 1f else 0f; settleSpeed = upSpeed / pullWay(); settleStart = System.nanoTime()
        if (!settling) { settling = true; o.postOnAnimation(settle) }
    }
    private val settle: Runnable = object : Runnable {
        override fun run() {
            val o = overlay ?: return
            if (!settling) return
            val t = (System.nanoTime() - settleStart) / 1e9f
            place(BoardDrawerPull.spring(settleFrom, settleTo, settleSpeed, t))
            if (t > 0.6f || t > 0.1f && kotlin.math.abs(at - settleTo) < 0.0015f) { settling = false; place(settleTo); if (settleTo == 0f) drop(o) }
            else o.postOnAnimation(this)
        }
    }
    private var barsBefore: Boolean? = null
    private fun giveBarsBack() {
        val before = barsBefore ?: return; barsBefore = null
        androidx.core.view.WindowCompat.getInsetsController(act.window, act.window.decorView).isAppearanceLightStatusBars = before
    }
    private fun drop(o: View) {
        giveBarsBack()
        settling = false; overlay = null; win = null; list = null; hideKeys(o); root.removeView(o)
    }
    private fun hideKeys(o: View) { (act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)?.hideSoftInputFromWindow(o.windowToken, 0) }

    /** The dark layer behind the window. It takes over a finger that pulls the window down or touches it while it moves. */
    private inner class Scrim(ctx: android.content.Context) : FrameLayout(ctx) {
        private val slop = android.view.ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
        private var x0 = 0f; private var y0 = 0f; private var from = 1f; private var mine = false; private var onList = false
        private var speedo: android.view.VelocityTracker? = null
        private fun listTop() = !onList || (list?.scrollY ?: 0) == 0
        private fun down(e: MotionEvent) {
            speedo?.recycle(); speedo = android.view.VelocityTracker.obtain().also { it.addMovement(e) }
            x0 = e.x; y0 = e.y
            // a drawer that is still on its way is caught; one that is as good as there takes the touch as if it were
            mine = settling && !(settleTo == 1f && at > 0.96f)
            if (settling && !mine) place(1f)
            settling = false; from = at
            val at = IntArray(2); list?.getLocationInWindow(at); val me = IntArray(2); getLocationInWindow(me)
            onList = e.y >= at[1] - me[1]
        }
        private fun follow(e: MotionEvent) {
            speedo?.addMovement(e)
            if (!mine && BoardDrawerPull.closes(listTop(), e.y - y0, e.x - x0, slop)) { mine = true; y0 = e.y; from = at }
            if (mine) place(BoardDrawerPull.progress(from, y0 - e.y, pullWay()))
        }
        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) { MotionEvent.ACTION_DOWN -> down(e); MotionEvent.ACTION_MOVE -> follow(e) }
            return mine
        }
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> { val before = mine; follow(e); if (mine && !before) isPressed = false }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (mine) {
                    mine = false; isPressed = false
                    speedo?.addMovement(e); speedo?.computeCurrentVelocity(1000, dp(6000))
                    pullEnd(if (e.actionMasked == MotionEvent.ACTION_CANCEL) 0f else -(speedo?.yVelocity ?: 0f), from > 0.75f)
                    cancelLongPress(); return true
                }
            }
            return if (mine) true else super.onTouchEvent(e)
        }
    }

    private var all: List<BoardApp> = emptyList()
    private lateinit var grid: IndexGrid

    val isOpen get() = overlay != null
    private var title = "All Apps"
    private var titleBarRef: TitleBar? = null
    private var nameFont = uiFont                        // of the names under the icons (Settings, Look and feel, Text)
    /** Something search can find besides apps: what it says, where it belongs, what a tap does. */
    class Extra(val label: String, val place: String, val run: () -> Unit)
    /** App shortcuts, read off the main thread when a search starts. */
    var shortcuts: () -> List<Extra> = { emptyList() }
    var settingsRows: () -> List<Extra> = { emptyList() }
    var searchWeb: (String) -> Unit = {}
    private var foundShortcuts: List<Extra>? = null
    /** Style, columns, icon size and names (Settings, App drawer), read when the drawer opens. */
    var look: () -> BoardDrawerLook.Look = { BoardDrawerLook.Look() }
    /** The category of an app, for the tabs; null keeps the drawer without tabs. */
    var categoryOf: ((BoardApp) -> String)? = null
    /** An app was held: the app and the place on the screen. */
    var onHold: (BoardApp, Float, Float) -> Unit = { _, _, _ -> }
    private var tab = BoardDrawerCategories.ALL_APPS
    private var labelLook = BoardDrawerLabelStyle.Look()
    private var searchLook = BoardSearchBarLook.Look()
    private var searchBox: View? = null
    private var searchToday: android.graphics.drawable.Drawable? = null
    private var searchTodayInk = 0
    private var searchTodayHint = 0

    /** Reads how names look (Settings, App drawer, Labels); an open drawer shows it at once. */
    fun applyLabelPrefs() {
        val all = act.getSharedPreferences("board", android.content.Context.MODE_PRIVATE).all
        labelLook = BoardDrawerLabelStyle.look(
            all[BoardDrawerLabelStyle.SIZE_KEY] as? String,
            (all[BoardDrawerLabelStyle.LINES_KEY] as? Number)?.toInt(),
            all[BoardDrawerLabelStyle.COLOR_KEY] as? String,
            all[BoardDrawerLabelStyle.BG_KEY] as? String
        )
        searchLook = BoardSearchBarLook.look(all)
        restyleSearch()
        nameFont = BoardHomeIconStyle.family(BoardLookFeel.now.font)?.let { Typeface.create(it, Typeface.NORMAL) } ?: uiFont
        titleBarRef?.titleInk = BoardLookFeel.title(ink, BoardLookFeel.now.accent, case, ::contrastRatio)
        titleBarRef?.invalidate()
        if (overlay != null) grid.invalidate()
    }

    /** One row of tabs that scrolls sideways when it does not fit. */
    private fun tabRow(pick: (String) -> Unit): View? {
        val of = categoryOf ?: return null
        val tabs = BoardDrawerCategories.getActiveCategories(BoardDrawerCategories.systemCategories(), all.associate { it.pkg to of(it) })
        if (tabs.size < 3) return null
        if (tab !in tabs) tab = BoardDrawerCategories.ALL_APPS
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
        fun fill() {
            row.removeAllViews()
            for (t in tabs) row.addView(android.widget.TextView(act).apply {
                val on = t == tab
                text = t; typeface = uiFont; textSize = 14f; gravity = Gravity.CENTER; isSelected = on; contentDescription = t
                val mark = BoardLookFeel.now.accent ?: ink                 // the chosen tab wears the accent colour
                setTextColor(if (!on) ink else if (contrastRatio(Color.WHITE, mark) >= contrastRatio(Color.BLACK, mark)) (if (mark == ink) paper else Color.WHITE) else Color.BLACK)
                background = rect(if (on) mark else paper, dp(1.5f))
                minHeight = dp(BoardA11yTargets.MIN_TARGET_DP).toInt(); minWidth = dp(BoardA11yTargets.MIN_TARGET_DP).toInt(); setPadding(dp(14).toInt(), 0, dp(14).toInt(), 0)
                setOnClickListener { tab = t; fill(); pick(t) }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6).toInt() })
        }
        fill()
        return android.widget.HorizontalScrollView(act).apply {
            post { row.getChildAt(tabs.indexOf(tab))?.let { scrollTo((it.left - dp(40).toInt()).coerceAtLeast(0), 0) } }     // the chosen tab is in view
            isHorizontalScrollBarEnabled = false; addView(row); setPadding(dp(12).toInt(), 0, dp(12).toInt(), dp(4).toInt()); clipToPadding = false }
    }
    private fun inTab() = categoryOf?.let { of -> if (tab == BoardDrawerCategories.ALL_APPS) all else all.filter { of(it) == tab } } ?: all

    private var tapAction: (BoardApp) -> Unit = { it.launch(null) }

    fun show(apps: List<BoardApp>, title: String = "All Apps", focusSearch: Boolean = false, startTab: String = BoardDrawerCategories.ALL_APPS, grow: Boolean = true, onTap: (BoardApp) -> Unit = { it.launch(null) }) {
        if (overlay != null) return
        this.title = title; this.tapAction = onTap
        all = apps                                   // already in the order chosen in Settings, App drawer, Sort apps by

        val scrim = Scrim(act)
        scrim.setBackgroundColor(BoardTheme.scrim)
        scrim.setOnClickListener { hide() }

        val l = look(); applyLabelPrefs()
        val frame = BoardDrawerLook.frame(l.style)
        val win = LinearLayout(act)
        win.orientation = LinearLayout.VERTICAL
        win.background = BoardKitArt.window(d, room = 0f) ?: rect(paper, dp(2))
        win.setOnClickListener { } // swallow
        win.background?.alpha = frame.alpha
        if (l.style == BoardDrawerLook.Style.FULL) {                    // clear of the clock and of the bar at the bottom
            val bar = androidx.core.view.WindowCompat.getInsetsController(act.window, act.window.decorView)      // the clock is dark on a light window
            barsBefore = bar.isAppearanceLightStatusBars; bar.isAppearanceLightStatusBars = androidx.core.graphics.ColorUtils.calculateLuminance(paper) > 0.5
            val bars = androidx.core.view.ViewCompat.getRootWindowInsets(root)?.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            win.setPadding(0, bars?.top ?: 0, 0, bars?.bottom ?: 0)
        }
        val lp = FrameLayout.LayoutParams((root.width * frame.width).toInt().coerceAtLeast(dp(360).toInt()),
            (root.height * frame.height).toInt())
        lp.gravity = Gravity.CENTER
        win.layoutParams = lp

        // title bar: close box + pinstripes + centered "All Apps"
        val tb = TitleBar(act) { hide() }
        titleBarRef = tb
        win.addView(tb, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28).toInt()))

        // search field: inset recessed field with a magnifier glyph
        val search = EditText(act)
        search.hint = "Search"
        search.typeface = uiFont; search.textSize = 18f; search.setTextColor(ink)
        search.setHintTextColor(BoardTheme.lo)
        search.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(BoardTheme.field); setStroke(dp(2).toInt(), Color.BLACK)
        }
        searchBox = search
        searchToday = search.background
        searchTodayInk = search.currentTextColor
        searchTodayHint = search.currentHintTextColor
        restyleSearch()
        val mag = BoardArt.glyphBitmap("magnifying-glass", dp(18).toInt(), ink)
        search.setCompoundDrawablesWithIntrinsicBounds(android.graphics.drawable.BitmapDrawable(act.resources, mag), null, null, null)
        search.compoundDrawablePadding = dp(8).toInt()
        search.setPadding(dp(12).toInt(), dp(8).toInt(), dp(12).toInt(), dp(8).toInt())
        search.isSingleLine = true
        // MIN_TARGET_DP: expand search field touch target to 48 dp.
        val slp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, max(dp(BoardA11yTargets.MIN_TARGET_DP).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT))
        slp.setMargins(dp(12).toInt(), dp(12).toInt(), dp(12).toInt(), dp(6).toInt())
        win.addView(search, slp)
        val full = title == "All Apps"                       // the whole search; the lists of hidden apps and of apps to pick stay plain
        val extras = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12).toInt(), 0, dp(12).toInt(), dp(12).toInt()) }
        foundShortcuts = null
        search.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
        search.setOnEditorActionListener { _, id, _ ->
            val first = grid.first()
            if (id != android.view.inputmethod.EditorInfo.IME_ACTION_GO || search.text.isBlank()) false
            else { if (first != null) { hide(); tapAction(first) } else (0 until extras.childCount).map { extras.getChildAt(it) }.firstOrNull { it.isClickable }?.performClick(); true }
        }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scrim) { _, insets ->      // the list ends above the keyboard
            val ime = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom
            val top = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
            val h = if (ime > 0) root.height - ime - top - dp(8).toInt() else (root.height * frame.height).toInt()
            if (lp.height != h) { lp.height = h; lp.gravity = if (ime > 0) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.CENTER; lp.topMargin = if (ime > 0) top else 0; win.layoutParams = lp }
            insets
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { grid.filter(s?.toString() ?: ""); if (full) showExtras(extras, s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        grid = IndexGrid(act)
        grid.look = l
        tab = startTab
        if (full) tabRow { grid.setApps(inTab()); search.text.clear() }?.let { win.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
        val scroll = ScrollView(act); scroll.isFillViewport = true
        grid.setApps(if (full) inTab() else all)
        grid.onHeld = { app, x, y -> if (full) onHold(app, x, y) }
        grid.onLaunch = { app -> hide(); tapAction(app) }
        val column = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        column.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        column.addView(extras, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        scroll.addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        win.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim; this.win = win; list = scroll; at = 1f; settling = false
        if (grow) BoardAnim.growIn(win)
        if (focusSearch) search.post {
            search.requestFocus()
            (act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)?.showSoftInput(search, 0)
        }
    }

    /** Below the apps: matching app shortcuts, matching settings, and the web. */
    private fun showExtras(box: LinearLayout, q: String) {
        box.removeAllViews()
        if (q.isBlank()) return
        fun head(t: String) = box.addView(android.widget.TextView(act).apply { text = t; typeface = uiFont; textSize = 12f; setTextColor(ink); setPadding(dp(4).toInt(), dp(12).toInt(), 0, dp(4).toInt()) })
        fun row(e: Extra) = box.addView(android.widget.TextView(act).apply {
            text = if (e.place.isEmpty()) e.label else e.label + "  ·  " + e.place; contentDescription = if (e.place.isEmpty()) e.label else e.label + ", " + e.place
            typeface = uiFont; textSize = 15f; setTextColor(ink); gravity = Gravity.CENTER_VERTICAL
            minHeight = dp(BoardA11yTargets.MIN_TARGET_DP).toInt(); setPadding(dp(12).toInt(), dp(6).toInt(), dp(12).toInt(), dp(6).toInt())
            background = BoardKitArt.button(d, false) ?: rect(paper, dp(1.5f))
            setOnClickListener { hide(); e.run() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6).toInt() })
        val list = foundShortcuts
        if (list == null) {
            foundShortcuts = emptyList()
            Thread { val found = shortcuts(); box.post { foundShortcuts = found; if (box.isAttachedToWindow) (box.tag as? String)?.let { showExtras(box, it) } } }.start()
        }
        box.tag = q
        val cuts = BoardSearchRank.rank(q, list.orEmpty()) { it.label }.take(6)
        if (cuts.isNotEmpty()) { head("App shortcuts"); cuts.forEach { row(it) } }
        val rows = BoardSearchRank.rank(q, settingsRows()) { it.label }.take(6)
        if (rows.isNotEmpty()) { head("Board settings"); rows.forEach { row(it) } }
        head("Web"); row(Extra("Search the web for \"" + q.trim() + "\"", "") { searchWeb(q.trim()) })
    }

    fun hide() { val o = overlay ?: return; giveBarsBack(); searchBox = null; overlay = null; win = null; list = null; settling = false; BoardAnim.growOut(o as android.view.ViewGroup) { root.removeView(o) } }

    private fun restyleSearch() {
        val box = searchBox ?: return
        if (BoardSearchBarLook.isDefault(searchLook)) {
            box.background = searchToday
            if (box is TextView) { box.setTextColor(searchTodayInk); box.setHintTextColor(searchTodayHint) }
            return
        }
        box.background = searchBack()
        if (box is TextView) {
            val behind = BoardSearchBarLook.over(BoardSearchBarLook.fill(searchLook, BoardTheme.field), BoardTheme.paper)
            val inkC = BoardSearchBarLook.ink(searchLook, behind, searchTodayInk, BoardTheme.ink, BoardTheme.paper, ::contrastRatio)
            box.setTextColor(inkC); box.setHintTextColor(inkC)
            if (searchLook.shape == BoardSearchBarLook.Shape.PILL) {
                val pad = max(dp(12), BoardA11yTargets.minPx(d)).toInt()
                box.setPadding(pad, dp(8).toInt(), pad, dp(8).toInt())
            }
        }
    }

    private fun searchBack(): android.graphics.drawable.Drawable {
        val gd = android.graphics.drawable.GradientDrawable()
        gd.setColor(BoardSearchBarLook.fill(searchLook, BoardTheme.field))
        gd.cornerRadius = BoardSearchBarLook.radius(searchLook.shape, 10000f, d)
        gd.setStroke(BoardSearchBarLook.stroke(searchLook.shape, d).toInt().coerceAtLeast(1), BoardTheme.line)
        return gd
    }

    private fun rect(color: Int, border: Float) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color); setStroke(border.toInt(), Color.BLACK)
    }

    /** Board window title bar: close box at left, pinstripes flanking a centered pixel title. */
    @SuppressLint("ViewConstructor")
    inner class TitleBar(ctx: android.content.Context, val onClose: () -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER; color = ink }
        var titleInk = BoardLookFeel.title(ink, BoardLookFeel.now.accent, case, ::contrastRatio)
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
            tp.color = titleInk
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
        var look: BoardDrawerLook.Look = BoardDrawerLook.Look()
        private var apps: List<BoardApp> = emptyList()
        private var shown: List<BoardApp> = emptyList()
        var onLaunch: (BoardApp) -> Unit = {}
        var onHeld: (BoardApp, Float, Float) -> Unit = { _, _, _ -> }
        private val taps = android.view.GestureDetector(ctx, object : android.view.GestureDetector.SimpleOnGestureListener() {
            private fun at(e: MotionEvent) = hitRects.firstOrNull { it.first.contains(e.x, e.y) }?.second
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapUp(e: MotionEvent): Boolean { at(e)?.let { onLaunch(it) }; return true }
            override fun onLongPress(e: MotionEvent) { at(e)?.let { performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); onHeld(it, e.rawX, e.rawY) } }
        })
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont; textAlign = Paint.Align.CENTER }
        private var cellW = dp(96)                       // a chosen number of columns shares the whole width
        private var cols = 1; private var iconSize = dp(56); private var rowH = dp(92)
        private val hitRects = ArrayList<Pair<RectF, BoardApp>>()
        private val a11y = BoardTileA11y(this, { hitRects }) { app -> onLaunch(app) }
        init { androidx.core.view.ViewCompat.setAccessibilityDelegate(this, a11y) }
        override fun dispatchHoverEvent(e: MotionEvent): Boolean = a11y.dispatchHoverEvent(e) || super.dispatchHoverEvent(e)
        override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean = a11y.dispatchKeyEvent(e) || super.dispatchKeyEvent(e)

        fun setApps(list: List<BoardApp>) { apps = list; shown = list; requestLayout(); invalidate() }
        /** The best app for what is typed. */
        fun first(): BoardApp? = shown.firstOrNull()
        fun filter(q: String) {
            shown = if (q.isBlank()) apps else BoardSearchRank.rank(q, all) { it.label }      // a search always looks at every app
            requestLayout(); invalidate()
        }

        override fun onMeasure(w: Int, h: Int) {
            val width = MeasureSpec.getSize(w)
            cols = BoardDrawerLook.columns(look, width.toFloat(), dp(96)).coerceAtLeast(1)
            cellW = if (look.columns > 0) width / cols.toFloat() else dp(96)
            iconSize = BoardDrawerLook.icon(look, dp(56), cellW)
            rowH = BoardDrawerLook.rowHeight(look, iconSize, d)
            val rows = (shown.size + cols - 1) / cols
            setMeasuredDimension(width, max(dp(10).toInt(), rows * rowH.toInt() + dp(12).toInt()))
        }

        override fun onDraw(canvas: Canvas) {
            hitRects.clear()
            val width = width; val pad = (width - cols * cellW) / 2f
            shown.forEachIndexed { i, app ->
                val c = i % cols; val r = i / cols
                val cx = pad + c * cellW + cellW / 2
                val top = dp(6) + r * rowH
                val tl = cx - iconSize / 2
                BoardArt.drawApp(canvas, app.label, app.pkg, app.icon, tl, top, iconSize, iconSize)
                if (look.labels) drawName(canvas, app.label, cx, top + iconSize + dp(14))
                hitRects.add(RectF(cx - cellW / 2, top, cx + cellW / 2, top + rowH) to app)
            }
            a11y.drawn()
        }

        private fun ellipsize(s: String, maxW: Float): String {
            if (txt.measureText(s) <= maxW) return s
            var t = s; while (t.isNotEmpty() && txt.measureText("$t…") > maxW) t = t.dropLast(1); return "$t…"
        }

        private val back = Paint(Paint.ANTI_ALIAS_FLAG); private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = d; color = Color.BLACK }
        /** The name under an icon, in the chosen size, lines, colour and background (Settings, App drawer, Labels). */
        private fun drawName(canvas: Canvas, name: String, cx: Float, base: Float) {
            val st = labelLook
            val size = dp(12) * st.scale; txt.typeface = nameFont
            txt.textSize = BoardLookFeel.textSize(size, BoardLookFeel.now.scale, BoardLookFeel.room(rowH - iconSize - dp(4), BoardDrawerLabelStyle.lines(st.lines, 2)))
            val step = dp(13) * st.scale * txt.textSize / size
            val lines = wrap2(name, cellW - dp(8)).let { l -> if (BoardDrawerLabelStyle.lines(st.lines, 2) == 1 && l.size > 1) listOf(ellipsize(name, cellW - dp(8))) else l }
            txt.color = BoardDrawerLabelStyle.ink(st.color, st.background, ink, ink)
            if (st.background != BoardDrawerLabelStyle.Background.NONE) {
                val half = lines.maxOf { txt.measureText(it) } / 2 + dp(5); val top = base - dp(11) * st.scale; val bottom = base + (lines.size - 1) * step + dp(4)
                val round = BoardDrawerLabelStyle.radius(st.background, step + dp(2))
                back.color = BoardTheme.field; canvas.drawRoundRect(cx - half, top, cx + half, bottom, round, round, back); canvas.drawRoundRect(cx - half, top, cx + half, bottom, round, round, edge)
            }
            lines.forEachIndexed { li, ln -> canvas.drawText(ln, cx, base + li * step, txt) }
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

        @SuppressLint("ClickableViewAccessibility")          // the screen reader uses the nodes of BoardTileA11y
        override fun onTouchEvent(e: MotionEvent): Boolean = taps.onTouchEvent(e)
    }
}

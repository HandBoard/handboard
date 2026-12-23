package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Board Settings — a full-screen, full-screen Settings app in Board's look, generated from the design
 * spec. A 304dp sidebar (Settings heading, search, Board card, 14 category list) sits beside
 * a main pane with its own bar (back / title / Done). Rows live in bordered group cards with dotted
 * separators. Nav rows (Desktop grid, Search bar style, Icon style…) drill into sub-pages. Every
 * control (toggle / select / stepper / slider / colour / action / info) persists to prefs under
 * set:<key>; live-wired features bridge to the launcher's callbacks.
 */
class BoardSettings(private val act: Activity, private val root: FrameLayout) {

    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d)
    private fun dpi(v: Number) = dp(v).toInt()
    private val boardFont = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private val prefs = act.getSharedPreferences("board", Activity.MODE_PRIVATE)

    private var overlay: View? = null
    private val popups = ArrayList<View>()
    val isOpen get() = overlay != null

    // --- launcher callbacks (live features) ---
    var themes: List<Pair<String, String>> = emptyList()
    var getTheme: () -> String = { "" }
    var setTheme: (String) -> Unit = {}
    var getNight: () -> String = { "system" }
    var setNight: (String) -> Unit = {}
    var getLabels: () -> Boolean = { true }
    var setLabels: (Boolean) -> Unit = {}
    var onResetHome: () -> Unit = {}
    var onBadges: () -> Unit = {}
    var onHiddenApps: () -> Unit = {}
    var onPages: () -> Unit = {}
    var onQuickSetup: () -> Unit = {}
    var onEditHome: () -> Unit = {}
    var onAddWidget: () -> Unit = {}
    var onChooseWallpaper: () -> Unit = {}
    /** Lets the user pick an app; gives its package and name. */
    var onPickApp: ((String, String) -> Unit) -> Unit = {}
    var hiddenCount: () -> Int = { 0 }
    var getBadgesOn: () -> Boolean = { true }
    var setBadgesOn: (Boolean) -> Unit = {}
    var onBackup: () -> Unit = {}
    var onRestore: () -> Unit = {}
    var onApply: (String) -> Unit = {}
    var onFontSelect: (String) -> Unit = {}
    var version: String = ""

    // --- category metadata: glyph + colours + section (from the design SX map) ---
    private data class CatMeta(val name: String, val glyph: String, val bg: Int, val fg: Int, val sec: Int)
    private val CATMETA = listOf(
        CatMeta("Home screen", "house", 0xFFEC8538.toInt(), Color.WHITE, 0),
        CatMeta("Home icons", "squares-four", 0xFF2867D8.toInt(), Color.WHITE, 0),
        CatMeta("Widgets", "puzzle-piece", 0xFF1F7A57.toInt(), Color.WHITE, 0),
        CatMeta("Dock", "app-window", 0xFF4C6472.toInt(), Color.WHITE, 0),
        CatMeta("Folders", "folder-simple", 0xFFF3C54A.toInt(), 0xFF3A2C05.toInt(), 0),
        CatMeta("App drawer", "dots-nine", 0xFF5B3F8C.toInt(), Color.WHITE, 0),
        CatMeta("Look and feel", "palette", 0xFFD63B52.toInt(), Color.WHITE, 1),
        CatMeta("Night mode", "moon", 0xFF2A2F5C.toInt(), 0xFFE3DDF6.toInt(), 1),
        CatMeta("Gestures and inputs", "hand-swipe-right", 0xFF0F5E63.toInt(), Color.WHITE, 1),
        CatMeta("Notification badges", "bell", 0xFFC22F2F.toInt(), Color.WHITE, 1),
        CatMeta("Integrations", "plugs-connected", 0xFF3558B0.toInt(), Color.WHITE, 2),
        CatMeta("Backup and import", "cloud-arrow-up", 0xFF5EA5D6.toInt(), Color.WHITE, 2),
        CatMeta("Advanced", "wrench", 0xFF383F45.toInt(), 0xFFF3C54A.toInt(), 2),
        CatMeta("About", "info", 0xFF89979E.toInt(), Color.WHITE, 3),
    )
    private fun meta(name: String) = CATMETA.firstOrNull { it.name == name }

    // --- navigation state ---
    private var currentCat: String = CATMETA.first().name
    private var subPage: String? = null
    private var query: String = ""
    private var narrow = false
    private var showingList = true

    private lateinit var sideCol: LinearLayout
    private lateinit var mainCol: LinearLayout
    private lateinit var sbody: LinearLayout
    private lateinit var mbarHolder: FrameLayout
    private lateinit var previewHolder: FrameLayout
    private lateinit var detail: LinearLayout
    private var currentPreview: BoardPreview? = null
    private var searchField: EditText? = null

    /** Opens Settings at the page of a row. */
    fun openAt(r: BoardSettingsSpec.Row) {
        show(); query = ""
        currentCat = r.path.first(); subPage = if (r.path.size >= 3) r.path[1] else null
        showingList = false; rebuild()
    }

    fun show() {
        hide()
        val scrim = FrameLayout(act)
        scrim.setBackgroundColor(BoardTheme.paper)
        scrim.setOnClickListener {}

        val win = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BoardTheme.case) }
        win.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        narrow = root.width < dp(760)
        // sit below the system status bar (and above the gesture nav inset)
        val insets = androidx.core.view.ViewCompat.getRootWindowInsets(root)
        val statusTop = insets?.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())?.top ?: dpi(24)
        val navBottom = insets?.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        win.setPadding(0, statusTop, 0, navBottom)

        win.addView(TitleBar(act, "Board Settings") { hide() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(26)))

        val body = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }

        // ---- sidebar ----
        sideCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BoardTheme.case) }
        sideCol.addView(TextView(act).apply {
            text = "Settings"; typeface = Typeface.create(boardFont, Typeface.BOLD); textSize = 22f
            setTextColor(BoardTheme.ink); gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(16), 0, dpi(16), 0)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(BoardA11yTargets.MIN_TARGET_DP)))
        sideCol.addView(searchBar())
        sbody = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(12), dpi(4), dpi(12), dpi(16)) }
        sideCol.addView(ScrollView(act).apply { addView(sbody) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // ---- main ----
        mainCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BoardTheme.paper) }
        mbarHolder = FrameLayout(act).apply { setBackgroundColor(BoardTheme.case) }
        val mbarSep = View(act).apply { setBackgroundColor(Color.BLACK) }
        detail = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(16), dpi(12), dpi(16), dpi(24)) }
        previewHolder = FrameLayout(act).apply { setBackgroundColor(BoardTheme.paper); setPadding(dpi(12), dpi(10), dpi(12), dpi(6)) }
        mainCol.addView(mbarHolder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(BoardA11yTargets.MIN_TARGET_DP)))
        mainCol.addView(mbarSep, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(2)))
        mainCol.addView(previewHolder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        mainCol.addView(ScrollView(act).apply { isFillViewport = true; addView(detail) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        if (narrow) {
            body.addView(sideCol, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            body.addView(mainCol, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        } else {
            body.addView(sideCol, LinearLayout.LayoutParams(dpi(300), ViewGroup.LayoutParams.MATCH_PARENT))
            body.addView(View(act).apply { setBackgroundColor(Color.BLACK) }, LinearLayout.LayoutParams(dpi(2), ViewGroup.LayoutParams.MATCH_PARENT))
            body.addView(mainCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
        win.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
        // grow-open (design: spring 300/0.88 ≈ a gentle overshoot, 620ms; instant under reduce motion)
        if (!reduceMotion()) {
            win.alpha = 0f; win.scaleX = 0.90f; win.scaleY = 0.90f
            win.pivotX = root.width / 2f; win.pivotY = root.height * 0.6f
            win.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(620)
                .setInterpolator(android.view.animation.OvershootInterpolator(0.9f)).start()
        }
        rebuild()
    }

    private fun reduceMotion() = prefs.getBoolean("set:still", false)

    fun hide() {
        clearPopups()
        val o = overlay ?: return
        overlay = null
        if (reduceMotion()) { root.removeView(o); return }
        val win = (o as? FrameLayout)?.getChildAt(0)
        (win ?: o).pivotX = root.width / 2f; (win ?: o).pivotY = root.height * 0.6f
        (win ?: o).animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setDuration(420)
            .withEndAction { root.removeView(o) }.start()
    }

    /** The Back key: one step at a time. A list of choices closes, a page goes to the page above it, the first page closes Settings. */
    fun back() {
        when {
            popups.isNotEmpty() -> clearPopups()
            subPage != null -> { subPage = null; rebuild() }
            narrow && !showingList -> { showingList = true; rebuild() }
            query.isNotEmpty() -> searchField?.setText("")
            else -> hide()
        }
    }

    private fun rebuild() { applyPaneVisibility(); buildSbody(); buildMbar(); buildDetail() }

    private fun applyPaneVisibility() {
        if (!narrow) { sideCol.visibility = View.VISIBLE; mainCol.visibility = View.VISIBLE; return }
        sideCol.visibility = if (showingList) View.VISIBLE else View.GONE
        mainCol.visibility = if (showingList) View.GONE else View.VISIBLE
    }

    // ================= sidebar body =================
    private fun buildSbody() {
        sbody.removeAllViews()
        if (query.isNotEmpty()) { buildSearchResults(); return }
        sbody.addView(boardCard())
        for (sec in 0..3) {
            val rows = CATMETA.filter { it.sec == sec && hasRows(it.name) }
            if (rows.isEmpty()) continue
            val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = cardBg() }
            rows.forEachIndexed { i, m ->
                if (i > 0) card.addView(dots())
                card.addView(sideCatRow(m, m.name == currentCat))
            }
            sbody.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dpi(14); rightMargin = dpi(2); bottomMargin = dpi(16) })
        }
    }

    private fun buildSearchResults() {
        val q = query.lowercase()
        val hits = CATMETA.filter { hasRows(it.name) }.flatMap { m -> augmentedRows(m.name).map { m to it } }
            .filter { (_, r) -> r.label.lowercase().contains(q) || r.path.any { it.lowercase().contains(q) } }
            .take(60)
        if (hits.isEmpty()) { sbody.addView(muted("No settings match.")); return }
        val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = cardBg() }
        hits.forEachIndexed { i, (m, r) ->
            if (i > 0) card.addView(dots())
            val row = rowBase()
            val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            col.addView(tv(r.label, 14f, BoardTheme.ink))
            col.addView(tv("${m.name} › ${r.path.drop(1).joinToString(" › ")}", 11f, BoardTheme.lo))
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(chev())
            row.setOnClickListener {
                currentCat = m.name; subPage = if (r.path.size >= 3) r.path[1] else null
                query = ""; searchField?.setText(""); showingList = false; rebuild()
            }
            card.addView(row)
        }
        sbody.addView(card)
    }

    private fun boardCard(): View {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = cardBg(); setPadding(dpi(10), dpi(10), dpi(10), dpi(10))
        }
        row.addView(catIconView(CatMeta("Board", "device-tablet", BoardTheme.ink, 0xFFF3C54A.toInt(), 0), dpi(30).toInt()),
            LinearLayout.LayoutParams(dpi(30).toInt(), dpi(32).toInt()))
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(12), 0, 0, 0) }
        col.addView(tv("Board", 14f, BoardTheme.ink, true))
        col.addView(tv("Default home app", 11f, BoardTheme.lo))
        row.addView(col)
        row.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dpi(16) }
        return row
    }

    private fun sideCatRow(m: CatMeta, sel: Boolean): View {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); setPadding(dpi(10), dpi(6), dpi(10), dpi(6))
            setBackgroundColor(if (sel) BoardTheme.ink else Color.TRANSPARENT)
            isClickable = true; contentDescription = m.name
            setOnClickListener { currentCat = m.name; subPage = null; query = ""; searchField?.setText(""); showingList = false; rebuild() }
        }
        row.addView(catIconView(m, dpi(24).toInt()), LinearLayout.LayoutParams(dpi(24).toInt(), dpi(26).toInt()))
        row.addView(TextView(act).apply {
            text = m.name; typeface = if (sel) Typeface.create(boardFont, Typeface.BOLD) else boardFont
            textSize = 14f; setTextColor(if (sel) BoardTheme.paper else BoardTheme.ink)
            setPadding(dpi(12), 0, 0, 0)
        })
        return row
    }

    // ================= main bar + detail =================
    private fun buildMbar() {
        mbarHolder.removeAllViews()
        val root2 = this.root
        val title = subPage ?: currentCat
        // centered title
        mbarHolder.addView(tv(title, 15f, BoardTheme.ink, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply { gravity = Gravity.CENTER })
        // left: back
        val backLabel = when {
            subPage != null -> "‹ ${currentCat}"
            narrow -> "‹ Settings"
            else -> null
        }
        if (backLabel != null) mbarHolder.addView(tb(backLabel) {
            if (subPage != null) { subPage = null; rebuild() } else { showingList = true; rebuild() }
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL })
        // right: Done on root
        if (subPage == null) mbarHolder.addView(tb("Done") { hide() },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL })
    }

    private fun tb(text: String, onClick: () -> Unit) = tv(text, 14f, BoardTheme.ink, true).apply {
        gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(14), 0, dpi(14), 0); minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP)
        isClickable = true; setOnClickListener { onClick() }
    }

    private fun previewKind(): String? = when {
        query.isNotEmpty() -> null
        currentCat == "Home screen" && (subPage == null || subPage == "Desktop grid") -> "home"
        currentCat == "Home icons" -> "icons"
        currentCat == "Notification badges" -> "badges"
        currentCat == "Night mode" -> "night"
        currentCat == "Dock" -> "dock"
        currentCat == "Look and feel" && subPage == null -> "motion"
        else -> null
    }

    private fun buildPreview() {
        previewHolder.removeAllViews()
        currentPreview = null
        if (narrow && showingList) { previewHolder.visibility = View.GONE; return }
        val kind = previewKind()
        if (kind == null) { previewHolder.visibility = View.GONE; return }
        previewHolder.visibility = View.VISIBLE
        val pv = BoardPreview(act, kind)
        currentPreview = pv
        previewHolder.addView(pv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun buildDetail() {
        buildPreview()
        detail.removeAllViews()
        val rows = augmentedRows(currentCat)
        val sub = subPage
        if (sub != null) {
            renderGroups(rows.filter { it.path.getOrNull(1) == sub }, keyedBy = 2)
            return
        }
        // category page: level-1 entries in order; nav vs direct group
        val order = LinkedHashMap<String, MutableList<BoardSettingsSpec.Row>>()
        rows.forEach { r -> order.getOrPut(r.path.getOrNull(1) ?: "") { ArrayList() }.add(r) }
        order.forEach { (lvl1, group) ->
            val isNav = group.any { it.path.size >= 3 }
            if (isNav) {
                val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = cardBg() }
                card.addView(navRow(lvl1) { subPage = lvl1; rebuild() })
                detail.addView(card, groupLp())
            } else {
                if (lvl1.isNotEmpty()) detail.addView(sectionHeader(lvl1))
                val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = cardBg() }
                group.forEachIndexed { i, r -> if (i > 0) card.addView(dots()); card.addView(renderRow(r)) }
                detail.addView(card, groupLp())
            }
        }
    }

    /** render rows grouped by section at the given path depth, each section a card. */
    private fun renderGroups(rows: List<BoardSettingsSpec.Row>, keyedBy: Int) {
        val order = LinkedHashMap<String, MutableList<BoardSettingsSpec.Row>>()
        rows.forEach { r -> order.getOrPut(r.path.getOrNull(keyedBy) ?: "") { ArrayList() }.add(r) }
        order.forEach { (sec, group) ->
            if (sec.isNotEmpty()) detail.addView(sectionHeader(sec))
            val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = cardBg() }
            group.forEachIndexed { i, r -> if (i > 0) card.addView(dots()); card.addView(renderRow(r)) }
            detail.addView(card, groupLp())
        }
    }

    private fun groupLp() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        .apply { bottomMargin = dpi(10); rightMargin = dpi(2) }

    // ================= dynamic rows =================
    private fun augmentedRows(cat: String): List<BoardSettingsSpec.Row> {
        val base = BoardSettingsSpec.ROWS.filter { it.path.firstOrNull() == cat }.toMutableList()
        if (cat == "Look and feel" && themes.isNotEmpty())
            base.add(0, BoardSettingsSpec.Row(listOf("Look and feel", "Theme"), "select", "theme", "Theme",
                getTheme(), opts = themes.map { it.first to it.second }, live = "theme"))
        if (cat == "Look and feel")
            base.add(1, BoardSettingsSpec.Row(listOf("Look and feel", "Theme"), "select", "uiFont", "Font",
                BoardThemes.fontAsset(), opts = BoardThemes.FONTS.map { it.second to it.first }, live = "font"))
        if (cat == "App drawer")
            base.add(BoardSettingsSpec.Row(listOf("App drawer", "Hide apps", "Hidden apps"), "action", "manageHidden",
                "Manage hidden apps (${hiddenCount()})", null))
        return base.filter { BoardLive.shown(it.type, it.key, it.type == "action" && actionFor(it) != null) }
    }
    /** A page without a working setting is not listed. */
    private fun hasRows(cat: String) = augmentedRows(cat).any { it.type != "info" } || cat == "About"

    // ================= value storage (with live bridges) =================
    private fun pkey(k: String) = "set:$k"
    private fun readBool(r: BoardSettingsSpec.Row) = when (r.key) {
        "names" -> getLabels(); "badgesOn" -> getBadgesOn()
        else -> prefs.getBoolean(pkey(r.key ?: ""), r.def as? Boolean ?: false)
    }
    private fun readStr(r: BoardSettingsSpec.Row) = when (r.key) {
        "night" -> getNight(); "theme" -> getTheme()
        else -> prefs.getString(pkey(r.key ?: ""), r.def as? String ?: "") ?: (r.def as? String ?: "")
    }
    private fun readInt(r: BoardSettingsSpec.Row) = prefs.getInt(pkey(r.key ?: ""), (r.def as? Number)?.toInt() ?: r.min)
    private fun writeBool(r: BoardSettingsSpec.Row, v: Boolean) {
        when (r.key) { "names" -> setLabels(v); "badgesOn" -> setBadgesOn(v); else -> prefs.edit().putBoolean(pkey(r.key ?: ""), v).apply() }
        r.key?.let(onApply); currentPreview?.invalidate()
    }
    private fun writeStr(r: BoardSettingsSpec.Row, v: String) {
        when (r.key) {
            "night" -> setNight(v); "theme" -> setTheme(v)
            "uiFont" -> { onFontSelect(v); return }
            "badgeStyle" -> { prefs.edit().putString(pkey("badgeStyle"), v).apply(); setBadgesOn(!v.equals("none", true) && !v.equals("off", true)) }
            else -> prefs.edit().putString(pkey(r.key ?: ""), v).apply()
        }
        r.key?.let(onApply); currentPreview?.invalidate()
    }
    private fun writeInt(r: BoardSettingsSpec.Row, v: Int) { prefs.edit().putInt(pkey(r.key ?: ""), v).apply(); r.key?.let(onApply); currentPreview?.invalidate() }

    // ================= row renderers =================
    private fun renderRow(r: BoardSettingsSpec.Row): View = when (r.type) {
        "toggle" -> toggleRow(r); "select" -> selectRow(r); "stepper" -> stepperRow(r)
        "slider" -> sliderRow(r); "color" -> colorRow(r); "action" -> actionRow(r); "info" -> infoRow(r)
        else -> muted(r.label)
    }

    private fun toggleRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase(); var on = readBool(r)
        row.addView(tv(r.label, 14f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val chk = tv(if (on) "■" else "□", 18f, BoardTheme.ink)
        row.addView(chk)
        fun desc() { row.contentDescription = "${r.label}, ${if (on) "on" else "off"}, switch" }
        desc()
        row.setOnClickListener { on = !on; chk.text = if (on) "■" else "□"; desc(); writeBool(r, on) }
        return row
    }

    private fun selectRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase()
        row.addView(tv(r.label, 14f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val cur = readStr(r)
        val gesture = BoardGestureActions.byKey(r.key)
        fun shown(v: String): String {
            val app = if (gesture != null && v == BoardGestureActions.OPEN_APP) prefs.getString(gesture.appNameKey, "") ?: "" else ""
            return if (app.isNotEmpty()) "Open $app" else r.opts.firstOrNull { it.first == v }?.second ?: v
        }
        val valTv = tv(shown(cur), 13f, BoardTheme.lo)
        row.addView(valTv); row.addView(chev())
        fun desc() { row.contentDescription = "${r.label}, ${valTv.text}" }
        desc()
        row.setOnClickListener {
            if (r.opts.isEmpty()) return@setOnClickListener
            pickerPopup(r.label, r.opts, readStr(r)) { v ->
                if (gesture != null && v == BoardGestureActions.OPEN_APP) {
                    onPickApp { pkg, name -> prefs.edit().putString(gesture.appKey, pkg).putString(gesture.appNameKey, name).apply(); writeStr(r, v); valTv.text = shown(v); desc() }
                    return@pickerPopup
                }
                writeStr(r, v); valTv.text = shown(v); desc(); glimpse(r)
                if (r.key == "theme" || r.key == "night") rebuild()
            }
        }
        return row
    }

    /** Lets the real home screen show through while a size or strength is being dragged. */
    private fun peek(on: Boolean) {
        val o = overlay ?: return
        o.animate().cancel()
        if (reduceMotion()) o.alpha = if (on) PEEK_ALPHA else 1f else o.animate().alpha(if (on) PEEK_ALPHA else 1f).setDuration(if (on) 140 else 220).start()
    }

    private val endGlimpse = Runnable { peek(false) }
    /** A tap on - or + shows the home for a moment, then Settings comes back. */
    private fun glimpse(r: BoardSettingsSpec.Row) {
        val o = overlay ?: return
        if (r.key !in BoardLive.PEEK) return
        peek(true); o.removeCallbacks(endGlimpse); o.postDelayed(endGlimpse, 1100)
    }
    private fun stepperRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase(); var v = readInt(r).coerceIn(r.min, r.max)
        row.addView(tv(r.label, 14f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val minus = stepBtn("–").apply { contentDescription = "Decrease ${r.label}" }
        val valTv = tv("$v", 15f, BoardTheme.ink).apply { gravity = Gravity.CENTER; minWidth = dpi(40) }
        val plus = stepBtn("+").apply { contentDescription = "Increase ${r.label}" }
        fun ann() { valTv.contentDescription = "${r.label}, $v" }
        ann()
        minus.setOnClickListener { if (v > r.min) { v--; valTv.text = "$v"; ann(); writeInt(r, v); glimpse(r) } }
        plus.setOnClickListener { if (v < r.max) { v++; valTv.text = "$v"; ann(); writeInt(r, v); glimpse(r) } }
        row.addView(minus); row.addView(valTv); row.addView(plus)
        return row
    }

    private fun sliderRow(r: BoardSettingsSpec.Row): View {
        val wrap = rowBase(); wrap.orientation = LinearLayout.VERTICAL; wrap.gravity = Gravity.NO_GRAVITY
        val top = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(tv(r.label, 14f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        var v = readInt(r).coerceIn(r.min, r.max)
        val valTv = tv("$v${r.unit}", 13f, BoardTheme.lo); top.addView(valTv)
        wrap.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        wrap.addView(Slider(act, r.min, r.max, v, r.label, { on -> if (r.key in BoardLive.PEEK) peek(on) }) { nv -> v = nv; valTv.text = "$v${r.unit}"; writeInt(r, v) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(28)).apply { topMargin = dpi(6); bottomMargin = dpi(4) })
        return wrap
    }

    private fun colorRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase()
        row.addView(tv(r.label, 14f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val cur = runCatching { Color.parseColor(readStr(r)) }.getOrDefault(Color.WHITE)
        val swatch = View(act).apply { background = GradientDrawable().apply { setColor(cur); setStroke(dpi(2), Color.BLACK) } }
        row.addView(swatch, LinearLayout.LayoutParams(dpi(34), dpi(22)))
        row.addView(chev())
        row.contentDescription = "${r.label}, colour"
        row.setOnClickListener {
            colorPopup(r.label, readStr(r)) { hex ->
                writeStr(r, hex); (swatch.background as GradientDrawable).setColor(runCatching { Color.parseColor(hex) }.getOrDefault(Color.WHITE))
            }
        }
        return row
    }

    private fun actionRow(r: BoardSettingsSpec.Row): View {
        val handler = actionFor(r); val enabled = handler != null
        val row = rowBase()
        row.addView(tv(r.label, 14f, if (enabled) BoardTheme.ink else BoardTheme.lo), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(if (enabled) chev() else tv("soon", 11f, BoardTheme.lo))
        if (enabled) row.setOnClickListener { handler!!() }
        return row
    }

    private fun infoRow(r: BoardSettingsSpec.Row): View {
        val value = if (r.label.startsWith("Version") || r.path.contains("Board")) "v$version" else ""
        val row = rowBase()
        row.addView(tv(r.label, 13f, BoardTheme.lo), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (value.isNotEmpty()) row.addView(tv(value, 13f, BoardTheme.lo))
        return row
    }

    private fun actionFor(r: BoardSettingsSpec.Row): (() -> Unit)? {
        val l = r.label.lowercase()
        return when {
            r.key == BoardPageLayout.ROW_KEY -> ({ onPages() })
            r.key == BoardFirstHome.ROW_KEY -> ({ onQuickSetup() })
            r.key == "editHome" -> ({ hide(); onEditHome() })
            r.key == "addWidget" -> ({ hide(); onAddWidget() })
            r.key == "manageHidden" -> ({ onHiddenApps(); hide() })
            l.contains("wallpaper") -> ({ onChooseWallpaper() })
            l.contains("grant") || l.contains("notification access") -> ({ onBadges() })
            l.contains("back up") || l.contains("backup") || l.contains("export") -> ({ onBackup() })
            l.contains("restore") || l.contains("import file") -> ({ onRestore(); hide() })
            l.contains("reset") && (l.contains("home") || l.contains("layout") || l.contains("desktop")) -> ({ onResetHome(); hide() })
            l.contains("reset") && l.contains("hidden") -> ({ clearHidden() })
            l.contains("reset all") || l.contains("reset settings") || l == "reset settings" -> ({ clearAllSettings() })
            l.contains("licen") -> ({ openUrl("https://github.com/HandBoard/handboard/blob/main/LICENSES.md") })
            l.contains("source") || l.contains("github") -> ({ openUrl("https://github.com/HandBoard/handboard") })
            l.contains("default home") -> ({ runCatching { act.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; Unit })
            else -> null
        }
    }

    private fun clearAllSettings() { val e = prefs.edit(); prefs.all.keys.filter { it.startsWith("set:") }.forEach { e.remove(it) }; e.apply(); onApply("*"); rebuild() }
    private fun clearHidden() { onApply("*"); hide() }
    private fun openUrl(u: String) { runCatching { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

    // ================= popups =================
    /** A list to choose from, over whatever is open. */
    fun choose(title: String, options: List<String>, current: String, onPick: (String) -> Unit) = pickerPopup(title, options.map { it to it }, current, onPick)

    private fun pickerPopup(title: String, opts: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
        popup(title) { col ->
            val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = cardBg() }
            opts.forEachIndexed { i, (v, lbl) ->
                if (i > 0) card.addView(dots())
                card.addView(rowBase().apply {
                    addView(tv(lbl, 14f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    if (v == current) addView(tv("●", 13f, BoardTheme.rubric))
                    setOnClickListener { onPick(v); clearPopups() }
                })
            }
            col.addView(card)
        }
    }

    private val palette = listOf(
        "#FFFFFF", "#FBF305", "#FF6403", "#DD0806", "#F20884", "#4600A5", "#0000D4", "#02ABEA",
        "#1FB714", "#006412", "#562C05", "#90713A", "#C0C0C0", "#808080", "#404040", "#000000"
    )
    private fun colorPopup(title: String, current: String, onPick: (String) -> Unit) {
        popup(title) { col ->
            var rowL: LinearLayout? = null
            palette.forEachIndexed { i, hex ->
                if (i % 8 == 0) { rowL = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dpi(3), 0, dpi(3)) }; col.addView(rowL) }
                val sel = hex.equals(current, true)
                rowL!!.addView(View(act).apply {
                    background = GradientDrawable().apply { setColor(Color.parseColor(hex)); setStroke(dpi(if (sel) 3 else 2), if (sel) BoardTheme.rubric else Color.BLACK) }
                    setOnClickListener { onPick(hex); clearPopups() }
                }, LinearLayout.LayoutParams(dpi(34), dpi(34)).apply { marginEnd = dpi(6) })
            }
        }
    }

    private fun popup(title: String, build: (LinearLayout) -> Unit) {
        val scrim = FrameLayout(act); scrim.setBackgroundColor(0x80000000.toInt()); scrim.setOnClickListener { clearPopups() }
        val win = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = windowBg(); setPadding(0, 0, dpi(3), dpi(3)); setOnClickListener {} }
        val lp = FrameLayout.LayoutParams(minOf((root.width * 0.8f).toInt(), dpi(380)), ViewGroup.LayoutParams.WRAP_CONTENT); lp.gravity = Gravity.CENTER; win.layoutParams = lp
        win.addView(TitleBar(act, title) { clearPopups() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(26)))
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(14), dpi(10), dpi(14), dpi(14)) }
        build(col)
        win.addView(ScrollView(act).apply { addView(col) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        popups.add(scrim)
    }
    private fun clearPopups() { popups.forEach { root.removeView(it) }; popups.clear() }

    // ================= search =================
    private fun searchBar(): View {
        val wrap = FrameLayout(act).apply { setPadding(dpi(16), dpi(8), dpi(16), dpi(12)); setBackgroundColor(BoardTheme.case) }
        val icon = BoardFontScale.scaled(18f, act.resources.configuration.fontScale.coerceAtLeast(1f))   // the magnifier grows with the text
        val f = EditText(act).apply {
            minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP)
            hint = "Search"; typeface = boardFont; textSize = 14f
            setTextColor(BoardTheme.ink); setHintTextColor(BoardTheme.lo)
            setPadding(dpi(icon + 18f), dpi(8), dpi(12), dpi(8))
            background = GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dpi(2), Color.BLACK) }
            isSingleLine = true
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) { query = s?.toString()?.trim() ?: ""; buildSbody() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        searchField = f
        wrap.addView(f, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        wrap.addView(ImageView(act).apply { setImageBitmap(BoardArt.glyphBitmap("magnifying-glass", dpi(icon).coerceAtLeast(10), BoardTheme.ink)) },
            FrameLayout.LayoutParams(dpi(icon), dpi(icon)).apply { gravity = Gravity.CENTER_VERTICAL; leftMargin = dpi(10) })
        return wrap
    }

    // ================= primitives =================
    private fun windowBg() = BoardKitArt.window(d) ?: LayerDrawable(arrayOf(
        GradientDrawable().apply { setColor(Color.BLACK) },
        GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
    )).apply { setLayerInset(0, dpi(3), dpi(3), 0, 0); setLayerInset(1, 0, 0, dpi(3), dpi(3)) }

    /** a group card: paper fill + black border + a hard offset shadow. */
    private fun cardBg() = BoardKitArt.window(d, room = 2f) ?: LayerDrawable(arrayOf(
        GradientDrawable().apply { setColor(Color.BLACK) },
        GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
    )).apply { setLayerInset(0, dpi(2), dpi(2), 0, 0); setLayerInset(1, 0, 0, dpi(2), dpi(2)) }

    private fun tv(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(act).apply {
        this.text = text; typeface = if (bold) Typeface.create(boardFont, Typeface.BOLD) else boardFont
        textSize = size; setTextColor(color)
    }
    private fun muted(t: String) = tv(t, 14f, BoardTheme.lo).apply { setPadding(dpi(4), dpi(10), 0, dpi(10)) }
    private fun header(t: String) = tv(t, 17f, BoardTheme.ink, true).apply { setPadding(0, dpi(6), 0, dpi(10)) }
    private fun sectionHeader(t: String) = tv(t.uppercase(), 11f, BoardTheme.lo, true).apply {
        setPadding(dpi(2), dpi(14), 0, dpi(6)); letterSpacing = 0.08f
    }
    private fun chev() = tv("›", 18f, BoardTheme.lo)
    private fun catHeader(name: String): View = header(name) // kept for compatibility (unused now)

    /** a row inside a group card: transparent, 48dp min target, dotted separators drawn between rows. */
    private fun rowBase(): LinearLayout = LinearLayout(act).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); setPadding(dpi(14), dpi(10), dpi(14), dpi(10))
    }

    private fun stepBtn(s: String) = tv(s, 18f, BoardTheme.ink).apply {
        // MIN_TARGET_DP: stepper button touch target 48 dp.
        gravity = Gravity.CENTER; minWidth = dpi(BoardA11yTargets.MIN_TARGET_DP); minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP)
        setPadding(dpi(10), dpi(6), dpi(10), dpi(6))
        background = BoardKitArt.button(d, false) ?: GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dpi(2), Color.BLACK) }
    }

    private fun navRow(label: String, onClick: () -> Unit) = rowBase().apply {
        addView(tv(label, 14f, BoardTheme.ink, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(chev()); isClickable = true; contentDescription = label; setOnClickListener { onClick() }
    }

    private fun dots() = Dots(act)
    private fun catIconView(m: CatMeta, px: Int) = ImageView(act).apply { setImageBitmap(catBitmap(m, px)); scaleType = ImageView.ScaleType.FIT_CENTER }
    private fun catBitmap(m: CatMeta, px: Int): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = m.bg; c.drawRect(0f, 0f, px.toFloat(), px.toFloat(), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.5f); p.color = Color.BLACK
        c.drawRect(dp(.75f), dp(.75f), px - dp(.75f), px - dp(.75f), p)
        val gs = (px * 0.64f).toInt().coerceAtLeast(6)
        val g = BoardArt.glyphBitmap(m.glyph, gs, m.fg)
        c.drawBitmap(g, (px - gs) / 2f, (px - gs) / 2f, null)
        return b
    }

    // ================= dotted divider =================
    @SuppressLint("ViewConstructor")
    inner class Dots(ctx: android.content.Context) : View(ctx) {
        private val p = Paint().apply { color = BoardTheme.lo; alpha = 160 }
        init { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dpi(1).toInt())) }
        override fun onDraw(c: Canvas) { var x = 0f; while (x < width) { c.drawRect(x, 0f, x + 1f, height.toFloat(), p); x += 2f } }
    }

    // ================= slider =================
    @SuppressLint("ViewConstructor")
    inner class Slider(ctx: android.content.Context, val lo: Int, val hi: Int, start: Int, val a11yLabel: String = "", val onDrag: (Boolean) -> Unit = {}, val onChange: (Int) -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private var value = start
        init { isFocusable = true; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES; updateDesc() }
        private fun updateDesc() { contentDescription = "$a11yLabel, $value" }
        private fun setVal(nv: Int) {
            val c = nv.coerceIn(lo, hi); if (c == value) return
            value = c; invalidate(); onChange(value); updateDesc()
            sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED)
        }
        override fun onInitializeAccessibilityNodeInfo(info: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = "android.widget.SeekBar"
            info.addAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            info.addAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            @Suppress("DEPRECATION")
            info.rangeInfo = android.view.accessibility.AccessibilityNodeInfo.RangeInfo.obtain(
                android.view.accessibility.AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, lo.toFloat(), hi.toFloat(), value.toFloat())
        }
        override fun performAccessibilityAction(action: Int, args: Bundle?): Boolean {
            val step = maxOf(1, (hi - lo) / 20)
            return when (action) {
                android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> { setVal(value + step); true }
                android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> { setVal(value - step); true }
                else -> super.performAccessibilityAction(action, args)
            }
        }
        override fun onDraw(c: Canvas) {
            val h = height.toFloat(); val w = width.toFloat(); val cy = h / 2; val trackT = dp(6)
            p.style = Paint.Style.FILL; p.color = BoardTheme.field; c.drawRect(0f, cy - trackT, w, cy + trackT, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = dp(2); p.color = Color.BLACK; c.drawRect(dp(1), cy - trackT, w - dp(1), cy + trackT, p)
            val frac = if (hi > lo) (value - lo).toFloat() / (hi - lo) else 0f
            val kx = (dp(8) + frac * (w - dp(16))).coerceIn(dp(8), w - dp(8))
            p.style = Paint.Style.FILL; p.color = BoardTheme.ink; c.drawRect(dp(2), cy - trackT + dp(2), kx, cy + trackT - dp(2), p)
            val kw = dp(10); p.color = BoardTheme.railFill; c.drawRect(kx - kw, cy - h / 2 + dp(2), kx + kw, cy + h / 2 - dp(2), p)
            p.style = Paint.Style.STROKE; p.color = Color.BLACK; p.strokeWidth = dp(2); c.drawRect(kx - kw, cy - h / 2 + dp(2), kx + kw, cy + h / 2 - dp(2), p)
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    val frac = ((e.x - dp(8)) / (width - dp(16))).coerceIn(0f, 1f)
                    if (e.actionMasked == MotionEvent.ACTION_DOWN) onDrag(true)
                    // every step takes effect at once, not only when the finger is lifted
                    val nv = Math.round(lo + frac * (hi - lo)); if (nv != value) { value = nv; invalidate(); onChange(value); updateDesc() }
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onDrag(false)
            }
            return true
        }
    }

    // ================= title bar =================
    @SuppressLint("ViewConstructor")
    inner class TitleBar(ctx: android.content.Context, val title: String, val onClose: () -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boardFont; textAlign = Paint.Align.CENTER; color = BoardTheme.ink }
        private val closeRect = RectF()
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            tp.textSize = dp(12)
            if (BoardKitArt.titleBar(c, w, h, d, title, tp, closeRect)) return
            p.style = Paint.Style.FILL; p.color = BoardTheme.case; c.drawRect(0f, 0f, w, h, p)
            p.color = Color.BLACK; p.strokeWidth = 2f; c.drawLine(0f, h - 1f, w, h - 1f, p)
            val s = dp(13); val cy = (h - s) / 2; closeRect.set(dp(10), cy, dp(10) + s, cy + s)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2f; c.drawRect(closeRect, p); p.style = Paint.Style.FILL
            tp.color = BoardTheme.ink; tp.textSize = dp(12); val tw = tp.measureText(title)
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

    private companion object { const val PEEK_ALPHA = 0.14f }
}

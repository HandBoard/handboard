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
 * Board Settings — the full designed panel: a 14-category sidebar (master/detail on narrow screens),
 * sectioned rows, live search, and every control type from the handover spec (toggle / select /
 * stepper / slider / colour / action / info). Every control persists to prefs under `set:<key>`;
 * the features that are wired to live behaviour bridge to the launcher's existing callbacks, and
 * every other control remembers its value (never a dead row) ready for the engine to consume.
 */
class BoardSettings(private val act: Activity, private val root: FrameLayout) {

    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d)
    private fun dpi(v: Number) = dp(v).toInt()
    private val boardFont = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.active.font) }.getOrDefault(Typeface.MONOSPACE)
    private val prefs = act.getSharedPreferences("board", Activity.MODE_PRIVATE)

    private var overlay: View? = null
    private val popups = ArrayList<View>()
    val isOpen get() = overlay != null

    // --- launcher callbacks (live features) ---
    var themes: List<Pair<String, String>> = emptyList() // id, name
    var getTheme: () -> String = { "" }
    var setTheme: (String) -> Unit = {}
    var getNight: () -> String = { "system" }
    var setNight: (String) -> Unit = {}
    var getLabels: () -> Boolean = { true }
    var setLabels: (Boolean) -> Unit = {}
    var onResetHome: () -> Unit = {}
    var onBadges: () -> Unit = {}
    var onHiddenApps: () -> Unit = {}
    var hiddenCount: () -> Int = { 0 }
    var getBadgesOn: () -> Boolean = { true }
    var setBadgesOn: (Boolean) -> Unit = {}
    var onBackup: () -> Unit = {}
    var onRestore: () -> Unit = {}
    var onApply: (String) -> Unit = {}   // called with a key after any spec value changes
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
    private var currentCat: String = BoardSettingsSpec.CATEGORIES.first()
    private var query: String = ""
    private lateinit var sidebar: LinearLayout
    private lateinit var detail: LinearLayout
    private var narrow = false
    private var showingList = true  // narrow mode: list vs detail

    fun show() {
        hide()
        val scrim = FrameLayout(act)
        scrim.setBackgroundColor(BoardTheme.scrim)
        scrim.setOnClickListener { hide() }

        val win = LinearLayout(act); win.orientation = LinearLayout.VERTICAL; win.setOnClickListener {}
        win.background = windowBg()
        win.setPadding(0, 0, dpi(3), dpi(3))
        narrow = root.width < dp(640)
        val w = if (narrow) (root.width * 0.94f).toInt() else minOf((root.width * 0.92f).toInt(), dpi(760))
        val lp = FrameLayout.LayoutParams(w, (root.height * 0.88f).toInt())
        lp.gravity = Gravity.CENTER; win.layoutParams = lp

        win.addView(TitleBar(act, "Board Settings") { hide() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(28)))
        win.addView(searchBar())

        val body = LinearLayout(act); body.orientation = LinearLayout.HORIZONTAL
        sidebar = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val sideScroll = ScrollView(act).apply { addView(sidebar); setBackgroundColor(BoardTheme.case) }
        detail = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(14), dpi(10), dpi(14), dpi(16)) }
        val detailScroll = ScrollView(act).apply { isFillViewport = true; addView(detail) }

        if (narrow) {
            body.addView(detailScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        } else {
            body.addView(sideScroll, LinearLayout.LayoutParams(dpi(168), ViewGroup.LayoutParams.MATCH_PARENT))
            val sep = View(act).apply { setBackgroundColor(Color.BLACK) }
            body.addView(sep, LinearLayout.LayoutParams(dpi(2), ViewGroup.LayoutParams.MATCH_PARENT))
            body.addView(detailScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
        win.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
        rebuild()
    }

    fun hide() { clearPopups(); overlay?.let { root.removeView(it) }; overlay = null }

    private fun rebuild() {
        buildSidebar()
        buildDetail()
    }

    private fun buildSidebar() {
        if (narrow) { sidebar.removeAllViews(); return }
        sidebar.removeAllViews()
        sidebar.addView(boardCard())
        for (sec in 0..3) {
            CATMETA.filter { it.sec == sec }.forEach { m ->
                sidebar.addView(sideCatRow(m, m.name == currentCat && query.isEmpty()))
            }
            if (sec < 3) sidebar.addView(sideDivider())
        }
    }

    private fun boardCard(): View {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(12), dpi(12), dpi(10), dpi(12)); setBackgroundColor(BoardTheme.case)
        }
        row.addView(catIconView(CatMeta("Board", "device-tablet", BoardTheme.ink, 0xFFF3C54A.toInt(), 0), dpi(26).toInt()),
            LinearLayout.LayoutParams(dpi(26).toInt(), dpi(26).toInt()))
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(10), 0, 0, 0) }
        col.addView(tv("Board", 14f, BoardTheme.ink, true))
        col.addView(tv("Default home app", 11f, BoardTheme.lo))
        row.addView(col)
        return row
    }

    private fun sideDivider() = View(act).apply {
        setBackgroundColor(BoardTheme.lo); alpha = 0.3f
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dpi(1).toInt()))
    }

    private fun sideCatRow(m: CatMeta, sel: Boolean): View {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(12), dpi(9), dpi(8), dpi(9))
            setBackgroundColor(if (sel) BoardTheme.ink else Color.TRANSPARENT)
            setOnClickListener { currentCat = m.name; query = ""; searchField?.setText(""); showingList = false; rebuild() }
        }
        row.addView(catIconView(m, dpi(22).toInt()), LinearLayout.LayoutParams(dpi(22).toInt(), dpi(22).toInt()))
        row.addView(TextView(act).apply {
            text = m.name; typeface = if (sel) Typeface.create(boardFont, Typeface.BOLD) else boardFont
            textSize = 13.5f; setTextColor(if (sel) BoardTheme.paper else BoardTheme.ink)
            setPadding(dpi(10), 0, 0, 0)
        })
        return row
    }

    private fun catIconView(m: CatMeta, px: Int) = ImageView(act).apply {
        setImageBitmap(catBitmap(m, px)); scaleType = ImageView.ScaleType.FIT_CENTER
    }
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

    private fun catHeader(name: String): View {
        val m = meta(name) ?: return header(name)
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(4), 0, dpi(10)) }
        row.addView(catIconView(m, dpi(28).toInt()), LinearLayout.LayoutParams(dpi(28).toInt(), dpi(28).toInt()))
        row.addView(tv(name, 17f, BoardTheme.ink, true).apply { setPadding(dpi(10), 0, 0, 0) })
        return row
    }

    private fun buildDetail() {
        detail.removeAllViews()
        if (query.isNotEmpty()) { buildSearchResults(); return }
        if (narrow && showingList) { buildCategoryList(); return }

        if (narrow) detail.addView(backRow("‹  All settings") { showingList = true; rebuild() })
        detail.addView(catHeader(currentCat))
        val rows = augmentedRows(currentCat)
        var lastSection = ""
        rows.forEach { r ->
            val section = r.path.drop(1).joinToString(" · ")
            if (section != lastSection && section.isNotEmpty()) { detail.addView(sectionHeader(section)); lastSection = section }
            detail.addView(renderRow(r))
        }
    }

    private fun buildCategoryList() {
        detail.addView(header("Settings"))
        for (sec in 0..3) {
            CATMETA.filter { it.sec == sec }.forEach { m ->
                detail.addView(rowBase().apply {
                    addView(catIconView(m, dpi(24).toInt()), LinearLayout.LayoutParams(dpi(24).toInt(), dpi(24).toInt()))
                    addView(tv(m.name, 15f, BoardTheme.ink).apply { setPadding(dpi(10), 0, 0, 0) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    addView(tv("›", 18f, BoardTheme.lo))
                    setOnClickListener { currentCat = m.name; showingList = false; rebuild() }
                })
            }
        }
    }

    private fun buildSearchResults() {
        detail.addView(header("Results for “$query”"))
        val q = query.lowercase()
        val hits = BoardSettingsSpec.CATEGORIES.flatMap { augmentedRows(it).map { r -> it to r } }
            .filter { (_, r) -> r.label.lowercase().contains(q) || r.path.any { p -> p.lowercase().contains(q) } }
        if (hits.isEmpty()) { detail.addView(muted("No matching settings.")); return }
        var lastCat = ""
        hits.take(80).forEach { (cat, r) ->
            if (cat != lastCat) { detail.addView(sectionHeader(catTitle(cat))); lastCat = cat }
            detail.addView(renderRow(r))
        }
    }

    // --- dynamic row augmentation: inject live rows the static spec can't carry ---
    private fun augmentedRows(cat: String): List<BoardSettingsSpec.Row> {
        val base = BoardSettingsSpec.ROWS.filter { it.path.firstOrNull() == cat }.toMutableList()
        if (cat == "Look and feel" && themes.isNotEmpty()) {
            base.add(0, BoardSettingsSpec.Row(
                listOf("Look and feel", "Theme"), "select", "theme", "Theme",
                getTheme(), opts = themes.map { it.first to it.second }, live = "theme"))
        }
        if (cat == "App drawer") {
            base.add(BoardSettingsSpec.Row(
                listOf("App drawer", "Hide apps", "Hidden apps"), "action", "manageHidden",
                "Manage hidden apps (${hiddenCount()})", null))
        }
        return base
    }

    // ================= value storage (with live bridges) =================
    private fun pkey(k: String) = "set:$k"

    private fun readBool(r: BoardSettingsSpec.Row): Boolean = when (r.key) {
        "names" -> getLabels()
        "badgesOn" -> getBadgesOn()
        else -> prefs.getBoolean(pkey(r.key ?: ""), r.def as? Boolean ?: false)
    }
    private fun readStr(r: BoardSettingsSpec.Row): String = when (r.key) {
        "night" -> getNight()
        "theme" -> getTheme()
        else -> prefs.getString(pkey(r.key ?: ""), r.def as? String ?: "") ?: (r.def as? String ?: "")
    }
    private fun readInt(r: BoardSettingsSpec.Row): Int =
        prefs.getInt(pkey(r.key ?: ""), (r.def as? Number)?.toInt() ?: r.min)

    private fun writeBool(r: BoardSettingsSpec.Row, v: Boolean) {
        when (r.key) {
            "names" -> setLabels(v)
            "badgesOn" -> setBadgesOn(v)
            else -> prefs.edit().putBoolean(pkey(r.key ?: ""), v).apply()
        }
        r.key?.let(onApply)
    }
    private fun writeStr(r: BoardSettingsSpec.Row, v: String) {
        when (r.key) {
            "night" -> setNight(v)
            "theme" -> setTheme(v)
            "badgeStyle" -> { prefs.edit().putString(pkey("badgeStyle"), v).apply(); setBadgesOn(!v.equals("None", true) && !v.equals("Off", true)) }
            else -> prefs.edit().putString(pkey(r.key ?: ""), v).apply()
        }
        r.key?.let(onApply)
    }
    private fun writeInt(r: BoardSettingsSpec.Row, v: Int) {
        prefs.edit().putInt(pkey(r.key ?: ""), v).apply(); r.key?.let(onApply)
    }

    // ================= row renderers =================
    private fun renderRow(r: BoardSettingsSpec.Row): View = when (r.type) {
        "toggle" -> toggleRow(r)
        "select" -> selectRow(r)
        "stepper" -> stepperRow(r)
        "slider" -> sliderRow(r)
        "color" -> colorRow(r)
        "action" -> actionRow(r)
        "info" -> infoRow(r)
        else -> muted(r.label)
    }

    private fun toggleRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase(); var on = readBool(r)
        row.addView(tv(r.label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val chk = tv(if (on) "■" else "□", 18f, BoardTheme.ink)
        row.addView(chk)
        row.setOnClickListener { on = !on; chk.text = if (on) "■" else "□"; writeBool(r, on) }
        return row
    }

    private fun selectRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase()
        row.addView(tv(r.label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val cur = readStr(r)
        val label = r.opts.firstOrNull { it.first == cur }?.second ?: cur
        val valTv = tv(label, 14f, BoardTheme.lo)
        row.addView(valTv); row.addView(tv("  ›", 18f, BoardTheme.lo))
        row.setOnClickListener {
            if (r.opts.isEmpty()) return@setOnClickListener
            pickerPopup(r.label, r.opts, readStr(r)) { v -> writeStr(r, v); valTv.text = r.opts.firstOrNull { it.first == v }?.second ?: v; if (r.key == "theme" || r.key == "night") rebuild() }
        }
        return row
    }

    private fun stepperRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase(); var v = readInt(r).coerceIn(r.min, r.max)
        row.addView(tv(r.label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val minus = stepBtn("–"); val valTv = tv("$v", 15f, BoardTheme.ink).apply { gravity = Gravity.CENTER; minWidth = dpi(36) }
        val plus = stepBtn("+")
        minus.setOnClickListener { if (v > r.min) { v--; valTv.text = "$v"; writeInt(r, v) } }
        plus.setOnClickListener { if (v < r.max) { v++; valTv.text = "$v"; writeInt(r, v) } }
        row.addView(minus); row.addView(valTv); row.addView(plus)
        return row
    }

    private fun sliderRow(r: BoardSettingsSpec.Row): View {
        val wrap = colBase()
        val top = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(tv(r.label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        var v = readInt(r).coerceIn(r.min, r.max)
        val valTv = tv("$v${r.unit}", 14f, BoardTheme.lo)
        top.addView(valTv)
        wrap.addView(top)
        wrap.addView(Slider(act, r.min, r.max, v) { nv -> v = nv; valTv.text = "$v${r.unit}"; writeInt(r, v) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(26)).apply { topMargin = dpi(8) })
        return wrap
    }

    private fun colorRow(r: BoardSettingsSpec.Row): View {
        val row = rowBase()
        row.addView(tv(r.label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val cur = runCatching { Color.parseColor(readStr(r)) }.getOrDefault(Color.WHITE)
        val swatch = View(act).apply {
            background = GradientDrawable().apply { setColor(cur); setStroke(dpi(2), Color.BLACK) }
        }
        row.addView(swatch, LinearLayout.LayoutParams(dpi(34), dpi(22)))
        row.setOnClickListener {
            colorPopup(r.label, readStr(r)) { hex ->
                writeStr(r, hex)
                (swatch.background as GradientDrawable).setColor(runCatching { Color.parseColor(hex) }.getOrDefault(Color.WHITE))
            }
        }
        return row
    }

    private fun actionRow(r: BoardSettingsSpec.Row): View {
        val handler = actionFor(r)
        val row = rowBase()
        val enabled = handler != null
        row.addView(tv(r.label, 15f, if (enabled) BoardTheme.ink else BoardTheme.lo), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(tv(if (enabled) "›" else "soon", if (enabled) 20f else 11f, BoardTheme.lo))
        if (enabled) row.setOnClickListener { handler!!() }
        return row
    }

    private fun infoRow(r: BoardSettingsSpec.Row): View {
        val value = when {
            r.label.startsWith("Version") || r.path.contains("Board") -> "v$version"
            else -> ""
        }
        val row = rowBase()
        row.addView(tv(r.label, 14f, BoardTheme.lo), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (value.isNotEmpty()) row.addView(tv(value, 14f, BoardTheme.lo))
        return row
    }

    /** Map action/label to a real handler, or null if not yet available (renders greyed "soon"). */
    private fun actionFor(r: BoardSettingsSpec.Row): (() -> Unit)? {
        val l = r.label.lowercase()
        return when {
            r.key == "manageHidden" -> ({ onHiddenApps(); hide() })
            l.contains("wallpaper") -> ({ runCatching { act.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }; Unit })
            l.contains("grant") || l.contains("notification access") -> ({ onBadges() })
            l.contains("back up") || l.contains("backup") || l.contains("export") -> ({ onBackup() })
            l.contains("restore") || l.contains("import file") -> ({ onRestore(); hide() })
            l.contains("reset") && (l.contains("home") || l.contains("layout") || l.contains("desktop")) -> ({ onResetHome(); hide() })
            l.contains("reset all") || l.contains("reset settings") -> ({ clearAllSettings() })
            l.contains("licen") -> ({ openUrl("https://github.com/HandBoard/handboard/blob/main/LICENSES.md") })
            l.contains("source") || l.contains("github") -> ({ openUrl("https://github.com/HandBoard/handboard") })
            else -> null
        }
    }

    private fun clearAllSettings() {
        val e = prefs.edit(); prefs.all.keys.filter { it.startsWith("set:") }.forEach { e.remove(it) }; e.apply()
        onApply("*"); rebuild()
    }
    private fun openUrl(u: String) { runCatching { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

    private fun countFor(cat: String) = augmentedRows(cat).count { it.type != "info" }

    // ================= popups =================
    private fun pickerPopup(title: String, opts: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
        popup(title) { col ->
            opts.forEach { (v, lbl) ->
                val sel = v == current
                col.addView(rowBase().apply {
                    addView(tv(lbl, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    if (sel) addView(tv("●", 14f, BoardTheme.rubric))
                    setOnClickListener { onPick(v); clearPopups() }
                })
            }
        }
    }

    // the classic 16-colour palette from the design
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
        val lp = FrameLayout.LayoutParams(minOf((root.width * 0.8f).toInt(), dpi(360)), ViewGroup.LayoutParams.WRAP_CONTENT); lp.gravity = Gravity.CENTER; win.layoutParams = lp
        win.addView(TitleBar(act, title) { clearPopups() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(28)))
        val sc = ScrollView(act); val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(14), dpi(10), dpi(14), dpi(14)) }
        build(col); sc.addView(col)
        win.addView(sc, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        popups.add(scrim)
    }
    private fun clearPopups() { popups.forEach { root.removeView(it) }; popups.clear() }

    // ================= search bar =================
    private var searchField: EditText? = null
    private fun searchBar(): View {
        val wrap = LinearLayout(act).apply { setPadding(dpi(12), dpi(10), dpi(12), dpi(6)); setBackgroundColor(BoardTheme.paper) }
        val f = EditText(act).apply {
            hint = "Search settings"; typeface = boardFont; textSize = 15f
            setTextColor(BoardTheme.ink); setHintTextColor(BoardTheme.lo)
            setPadding(dpi(12), dpi(10), dpi(12), dpi(10))
            background = GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dpi(2), Color.BLACK) }
            isSingleLine = true
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) { query = s?.toString()?.trim() ?: ""; buildSidebar(); buildDetail() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        searchField = f
        wrap.addView(f, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return wrap
    }

    // ================= primitives =================
    private fun catTitle(cat: String) = cat
    private fun windowBg() = LayerDrawable(arrayOf(
        GradientDrawable().apply { setColor(Color.BLACK) },
        GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
    )).apply { setLayerInset(0, dpi(3), dpi(3), 0, 0); setLayerInset(1, 0, 0, dpi(3), dpi(3)) }

    private fun tv(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(act).apply {
        this.text = text; typeface = if (bold) Typeface.create(boardFont, Typeface.BOLD) else boardFont
        textSize = size; setTextColor(color)
    }
    private fun muted(t: String) = tv(t, 14f, BoardTheme.lo).apply { setPadding(dpi(4), dpi(10), 0, dpi(10)) }
    private fun header(t: String) = tv(t, 17f, BoardTheme.ink, true).apply { setPadding(0, dpi(6), 0, dpi(10)) }
    private fun sectionHeader(t: String) = tv(t.uppercase(), 11f, BoardTheme.lo, true).apply {
        setPadding(0, dpi(14), 0, dpi(6)); letterSpacing = 0.08f
    }

    private fun rowBase(): LinearLayout = LinearLayout(act).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dpi(12), dpi(11), dpi(12), dpi(11))
        background = GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dpi(2), Color.BLACK) }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dpi(6) }
    }
    private fun colBase(): LinearLayout = rowBase().apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.NO_GRAVITY }

    private fun stepBtn(s: String) = tv(s, 18f, BoardTheme.ink).apply {
        gravity = Gravity.CENTER; minWidth = dpi(34)
        setPadding(dpi(10), dpi(4), dpi(10), dpi(4))
        background = GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dpi(2), Color.BLACK) }
    }

    private fun navRow(label: String, count: Int, onClick: () -> Unit) = rowBase().apply {
        addView(tv(label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(tv("$count  ›", 14f, BoardTheme.lo))
        setOnClickListener { onClick() }
    }
    private fun backRow(label: String, onClick: () -> Unit) = tv(label, 15f, BoardTheme.rubric, true).apply {
        setPadding(dpi(4), dpi(6), 0, dpi(10)); setOnClickListener { onClick() }
    }

    // ================= slider view =================
    @SuppressLint("ViewConstructor")
    inner class Slider(ctx: android.content.Context, val lo: Int, val hi: Int, start: Int, val onChange: (Int) -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private var value = start
        override fun onDraw(c: Canvas) {
            val h = height.toFloat(); val w = width.toFloat(); val cy = h / 2
            val trackT = dp(6)
            p.style = Paint.Style.FILL; p.color = BoardTheme.field
            c.drawRect(0f, cy - trackT, w, cy + trackT, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = dp(2); p.color = Color.BLACK
            c.drawRect(dp(1), cy - trackT, w - dp(1), cy + trackT, p)
            val frac = if (hi > lo) (value - lo).toFloat() / (hi - lo) else 0f
            val kx = (dp(8) + frac * (w - dp(16))).coerceIn(dp(8), w - dp(8))
            p.style = Paint.Style.FILL; p.color = BoardTheme.ink
            c.drawRect(dp(2), cy - trackT + dp(2), kx, cy + trackT - dp(2), p)
            // knob
            val kw = dp(10)
            p.color = BoardTheme.railFill; c.drawRect(kx - kw, cy - h / 2 + dp(2), kx + kw, cy + h / 2 - dp(2), p)
            p.style = Paint.Style.STROKE; p.color = Color.BLACK; p.strokeWidth = dp(2)
            c.drawRect(kx - kw, cy - h / 2 + dp(2), kx + kw, cy + h / 2 - dp(2), p)
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    val w = width.toFloat()
                    val frac = ((e.x - dp(8)) / (w - dp(16))).coerceIn(0f, 1f)
                    val nv = Math.round(lo + frac * (hi - lo))
                    if (nv != value) { value = nv; invalidate() }
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_UP -> onChange(value)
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

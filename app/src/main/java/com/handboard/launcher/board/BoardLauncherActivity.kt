package com.handboard.launcher.board

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.roundToInt

/** The real Board home (registers as a HOME app). */
class BoardLauncherActivity : Activity() {

    private lateinit var view: BoardLauncherView
    private lateinit var root: android.widget.FrameLayout
    private lateinit var index: BoardIndex
    private lateinit var menu: BoardMenu
    private lateinit var folder: BoardFolder
    private lateinit var settings: BoardSettings
    private lateinit var margin: BoardMargin
    private lateinit var prompt: BoardPrompt
    private val prefs by lazy { getSharedPreferences("board", MODE_PRIVATE) }
    private var allApps: List<BoardApp> = emptyList()
    private var hiddenApps: List<BoardApp> = emptyList()
    private var shownCounts: Map<String, Int> = emptyMap()
    private var tidyOffer: List<Pair<String, String>> = emptyList()   // folder name to remaining package
    private var tidyFolders = ""                                      // saved folders when the offer was made
    private var tidyEntry = -1                                        // saved folder the tidy state was loaded for
    private var recording = false                                     // the reload shows a tidy that already has its undo step
    private var barText = ""
    private var tidyAt = 0L                                           // uptime of the last tidy or undo step
    private val iconExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var iconGen = 0
    private val barLeaf = android.graphics.RectF()
    private val undoBar by lazy {
        BoardUndoBar(this).also {
            addContentView(it, android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL))
        }
    }

    private val appWidgetManager by lazy { android.appwidget.AppWidgetManager.getInstance(this) }
    private val appWidgetHost by lazy { android.appwidget.AppWidgetHost(this, 0x4254) }
    private var pendingWidgetId = -1
    private val pages = BoardPageManager()
    private lateinit var pagesWindow: BoardPagesWindow
    private lateinit var editBar: BoardEditBar
    private lateinit var iconPicker: BoardIconPicker
    private lateinit var pinWindow: BoardPinWindow
    private val shortcuts by lazy { BoardPinnedShortcuts(this) }
    private lateinit var widgetPicker: BoardWidgetPicker
    private lateinit var widgetBox: BoardWidgetBox
    private lateinit var widgetLayer: BoardWidgetLayer
    private var widgetForHome = false                                 // the widget being added goes to the home, not to the side panel
    private var shownDefault = false                                  // the first load opens on the default page
    private lateinit var quickSetup: BoardFirstHomeWindow

    /** Returns the current system wallpaper id, or -1 on any error. */
    private fun systemWallpaperId(): Int = try {
        WallpaperManager.getInstance(this).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    } catch (_: Exception) { -1 }

    /** Launches the system wallpaper picker; backs out safely if none is available. */
    private fun chooseWallpaper() {
        prefs.edit().putInt(WALL_BEFORE, systemWallpaperId()).putLong(WALL_ASKED, System.currentTimeMillis()).apply()          // saved: the system starts the home again when the wallpaper changes
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), BoardWallpaperSource.PICK_TITLE))
        } catch (_: android.content.ActivityNotFoundException) {
            prefs.edit().remove(WALL_ASKED).remove(WALL_BEFORE).apply()
        }
    }

    /** Applies the wallpaper source setting to the window. */
    private fun applyWallpaperMode() {
        val mode = BoardWallpaperSource.fromPrefs(prefs.all)
        if (BoardWallpaperSource.showsSystem(mode)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val freshStart = BoardFirstHome.opensAtStart(prefs.all)               // read before anything is saved
        BoardThemes.load(prefs)
        applyNight()
        root = android.widget.FrameLayout(this)
        view = BoardLauncherView(this)
        root.addView(view)
        widgetLayer = BoardWidgetLayer(this, view, appWidgetManager, appWidgetHost); view.widgets = widgetLayer
        root.addView(widgetLayer, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        widgetPicker = BoardWidgetPicker(this, root, appWidgetManager); widgetBox = BoardWidgetBox(this, root, view)
        view.onWidgetHold = { w -> widgetBox.show(w, { view.removeWidget(w) }) { saveWidgetSizes(); saveFolders() } }
        forgetRemovedWidgets(); forgetRemovedShortcuts()
        pinWindow = BoardPinWindow(this, root)
        view.onShortcutTap = { s, r -> val at = android.graphics.Rect().also { r.round(it) }; if (!shortcuts.start(s, at)) android.widget.Toast.makeText(this, "${s.label} cannot be opened", android.widget.Toast.LENGTH_SHORT).show() }
        view.onShortcutHold = { s, x, y ->
            menu.show(BoardApp(s.label, s.pkg, s.icon) {}, x, y, own = listOf(
                BoardPinRequests.RENAME_LABEL to { prompt.show("Rename shortcut", s.label) { n -> saveShortcutNames(BoardPinRequests.renamed(shortcutNames(), s.token, n)); loadApps() } },
                BoardPinRequests.REMOVE_LABEL to { view.removeItem(s.token) }), ownOnly = true)
        }
        BoardTileA11y.keepModal(root)
        index = BoardIndex(this, root)
        menu = BoardMenu(this, root)
        menu.onPin = { app -> pinApp(app) }
        view.onPin = { app -> pinApp(app) }
        view.onUnpin = { app -> unpinApp(app) }
        prompt = BoardPrompt(this, root)
        view.onAppLongPress = { app, x, y -> menu.show(app, x, y, shortcutsFor(app.pkg)) }
        view.onIconSwipe = { app, action, x, y ->
            val own = shortcutsFor(app.pkg)
            when (action) {
                BoardIconSwipe.Action.SHORTCUTS -> menu.show(app, x, y, own)
                BoardIconSwipe.Action.INFO -> runCatching { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                BoardIconSwipe.Action.OPEN -> app.launch(null)
                BoardIconSwipe.Action.SHORTCUT -> if (own.isEmpty()) menu.show(app, x, y, own) else own.first().second()
                BoardIconSwipe.Action.NONE -> {}
            }
        }
        menu.onRename = { app -> prompt.show("Rename app", app.label) { n -> setCustomLabel(app.pkg, n); loadApps(); if (index.isOpen) { index.hide(); index.show(allApps) } } }
        menu.style = { BoardHomeIconStyle.menu(prefs.getBoolean("set:lpShortcuts", true), prefs.getInt("set:lpMax", 4), prefs.getBoolean("set:lpEdit", true), prefs.getBoolean("set:lpInfo", true)) }
        menu.onHide = { app -> setHidden(app.pkg, true); loadApps(); if (index.isOpen) { index.hide(); index.show(allApps) } }
        folder = BoardFolder(this, root)
        folder.onChanged = { saveFolders() }
        folder.tileOf = { f -> view.tileRect(f) }
        folder.style = { BoardFolderStyle.window(prefs.getInt("set:fCols", 4), prefs.getInt("set:fIconSize", 100), prefs.getBoolean("set:fLabel", true), prefs.getString("set:fLabelSize", null), prefs.getBoolean("set:fAutoClose", true)) }
        folder.onRenameRequest = { f -> prompt.show("Rename folder", f.name) { n -> renameFolder(f, n.ifBlank { "Folder" }); showFolder(f) } }
        view.onOpenFolder = { f -> showFolder(f) }
        view.onTakeOut = { f, app, at -> takeOut(f, app, at) }
        view.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
            // a new window size (rotate, fold, split screen): the bar moves to the new last leaf
            if (barText.isNotEmpty() && (r - l != or - ol || b - t != ob - ot)) view.post { if (undoBar.isOpen) showTidyBar(barText) }
        }
        view.onLayoutWillChange = { undoSnapshot = snapshotLayout() }
        view.onLayoutChanged = {
            saveFolders()
            if (view.edit.isActive) { undoSnapshot?.let { view.edit.recordMove(listOf(it), listOf(snapshotLayout())) }; showEditBar() } else { showUndo(); keepSnackVisible() }
        }
        editBar = BoardEditBar(this, root)
        view.onEditChanged = { showEditBar() }
        iconPicker = BoardIconPicker(this, root)
        BoardIconOverride.load(prefs.getString(BoardIconOverride.KEY, null), BoardArtData.APPS.keys)
        menu.onChangeIcon = { app ->
            iconPicker.show(app.label, BoardIconOverride.chosen(app.pkg)) { icon ->
                prefs.edit().putString(BoardIconOverride.KEY, BoardIconOverride.changed(prefs.getString(BoardIconOverride.KEY, null), app.pkg, icon)).apply()
                BoardIconOverride.load(prefs.getString(BoardIconOverride.KEY, null), BoardArtData.APPS.keys)
                view.invalidate(); if (index.isOpen) { index.hide(); index.show(allApps) }
            }
        }
        menu.onSelect = { app -> index.hide(); startEdit(app) }
        view.onDropOnApp = { app -> reopenTidied(app) }

        settings = BoardSettings(this, root)
        settings.themes = BoardThemes.builtIn.map { it.id to it.name }
        settings.getTheme = { BoardThemes.active.id }
        settings.setTheme = { id -> BoardThemes.select(id, prefs); BoardWallpaper.invalidate(); recreate() }
        settings.onFontSelect = { asset -> BoardThemes.selectFont(asset, prefs); recreate() }
        settings.getNight = { prefs.getString("night", "system")!! }
        settings.setNight = { v -> prefs.edit().putString("night", v).apply(); applyNight(); view.invalidate() }
        settings.getLabels = { prefs.getBoolean("labels", true) }
        settings.setLabels = { on -> prefs.edit().putBoolean("labels", on).apply(); view.showLabels = on; view.invalidate() }
        settings.onResetHome = { resetHome() }
        settings.onBadges = { runCatching { startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        settings.getBadgesOn = { prefs.getBoolean("badges", true) }
        settings.setBadgesOn = { on -> prefs.edit().putBoolean("badges", on).apply(); view.badgesEnabled = on; view.invalidate() }
        settings.hiddenCount = { hiddenApps.size }
        pagesWindow = BoardPagesWindow(this, root)
        quickSetup = BoardFirstHomeWindow(this, root)
        settings.onEditHome = { startEdit(null) }
        settings.onAddWidget = { widgetPicker.show({ i -> view.cellsFor(i.minWidth, i.minHeight) }) { i -> addHomeWidget(i) } }
        settings.onPages = { pagesWindow.open(pageOwner) }
        settings.onHiddenApps = { index.show(hiddenApps, "Hidden Apps") { app -> setHidden(app.pkg, false); loadApps() } }
        settings.onChooseWallpaper = { chooseWallpaper() }
        settings.onQuickSetup = { settings.hide(); openQuickSetup(prefs.all.let { all -> BoardFirstHome.layoutKeys().all { (all[it] as? String).isNullOrBlank() } }) }       // nothing arranged yet (the app saves empty entries at its first start)
        BoardNotifications.onChange = { runOnUiThread { view.invalidate() } }

        margin = BoardMargin(this, root, appWidgetManager, appWidgetHost)
        margin.widgetIds = { prefs.getString("widgets", "")!!.split(",").mapNotNull { it.trim().toIntOrNull() } }
        margin.onAddWidget = { addWidget() }
        margin.onRemoveWidget = { id -> removeWidget(id) }
        view.onMarginReveal = { margin.show() }
        settings.onBackup = { backupLayout() }
        settings.onRestore = { restoreLayout() }
        settings.onApply = { key -> if (key == "orient" || key == "*") holdScreen(); if (key !in BoardLive.PEEK) BoardWallpaper.invalidate(); if (key == BoardWallpaperSource.KEY.removePrefix("set:") || key == "*") applyWallpaperMode(); view.applyPrefs(); view.invalidate(); if (key == "drSort" || key == "newApps" || key == "*") loadApps(); index.applyLabelPrefs(); if (key == "icons") refreshIcons(); if (key == "widgets") view.applyPrefs() }
        settings.version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0" }.getOrDefault("1.0")
        view.onEmptyLongPress = { settings.show() }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(root)
        applyWallpaperMode()
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            view.navDp = (nav / resources.displayMetrics.density).roundToInt().coerceAtLeast(0)
            view.invalidate()
            insets
        }
        view.onAz = { index.show(allApps) }
        view.onGesture = { g -> runGesture(g) }
        view.onGridChanged = { placeItems(view.leafItems().flatten()); syncPages() }
        view.onDrawerStart = {
            val g = BoardGestureActions.Gesture.SWIPE_UP
            (BoardGestureActions.parse(prefs.getString(g.prefKey, null), g) == BoardGestureActions.Action.DRAWER).also { if (it) index.pullStart(allApps) }
        }
        view.onDrawerPull = { up -> index.pullTo(BoardDrawerPull.progress(0f, up, index.pullWay())) }
        view.onDrawerLet = { speed -> index.pullEnd(speed, false) }
        index.shortcuts = { allApps.flatMap { app -> shortcutsFor(app.pkg).map { (label, go) -> BoardIndex.Extra(label, app.label, go) } } }
        index.settingsRows = { BoardSettingsSpec.ROWS.filter { it.type != "info" && it.type != "action" && BoardLive.shown(it.type, it.key, false) }.map { r -> BoardIndex.Extra(r.label, r.path.first()) { settings.openAt(r) } } }
        index.categoryOf = { app -> categoryOf(app.pkg) }
        index.look = { BoardDrawerLook.look(prefs.getString("set:drStyle", null), prefs.getInt("set:drCols", 0), prefs.getInt("set:drIconSize", 100), prefs.getBoolean("set:drLabel", true)) }
        index.look = { BoardDrawerLook.look(prefs.getString("set:drStyle", null), prefs.getInt("set:drCols", 0), prefs.getInt("set:drIconSize", 100), prefs.getBoolean("set:drLabel", true)) }
        index.onHold = { app, x, y ->
            menu.show(app, x, y, shortcutsFor(app.pkg), listOf("Change category" to {
                settings.choose("Category of ${app.label}", BoardDrawerCategories.systemCategories(), categoryOf(app.pkg)) { c ->
                    val own = BoardDrawerCategories.parseOverrides(prefs.getString(BoardDrawerCategories.KEY, null)) + (app.pkg to c)
                    prefs.edit().putString(BoardDrawerCategories.KEY, BoardDrawerCategories.saveOverrides(own)).apply()
                    index.hide(); index.show(allApps, startTab = c)
                }
            }))
        }
        index.searchWeb = { q ->
            runCatching { startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, q).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { android.widget.Toast.makeText(this, "No app for web search found", android.widget.Toast.LENGTH_SHORT).show() }
        }
        settings.onPickApp = { use -> index.show(allApps, "Open an app") { app -> use(app.pkg, app.label) } }
        view.post { handlePin(intent); if (setup != null) showQuickSetup() else if (OPENS_ON_FIRST_START && freshStart) openQuickSetup(true) }
    }

    // ---- "Add to home screen" of other apps (BoardPinRequests has the rules) ----
    private fun shortcutNames(): Map<String, String> = runCatching { val o = org.json.JSONObject(prefs.getString(SHORTCUT_NAMES, "") ?: ""); o.keys().asSequence().associateWith { o.getString(it) } }.getOrDefault(emptyMap())
    private fun saveShortcutNames(m: Map<String, String>) = prefs.edit().putString(SHORTCUT_NAMES, org.json.JSONObject(m).toString()).apply()

    /** Like a widget, a removed shortcut is let go at the next start, so Undo brings it back working. */
    private fun forgetRemovedShortcuts() {
        val pinned = shortcuts.pinned()?.keys ?: return
        val used = prefs.all.filterKeys { it != SHORTCUT_NAMES }.values.filterIsInstance<String>().filter { BoardPinRequests.PREFIX in it }
        val gone = pinned.filter { t -> used.none { t in it } }
        for (pkg in gone.mapNotNull { BoardPinRequests.parse(it)?.pkg }.distinct())
            shortcuts.unpin(pkg, (pinned - gone.toSet()).mapNotNull { BoardPinRequests.parse(it) }.filter { it.pkg == pkg }.map { it.id })
    }

    private fun handlePin(i: Intent?) {
        if (i == null) return
        val req = runCatching { getSystemService(android.content.pm.LauncherApps::class.java)?.getPinItemRequest(i) }.getOrNull() ?: return
        setIntent(Intent(Intent.ACTION_MAIN))                                    // asked once, also after the screen turns
        val allow = BoardPinRequests.allow(prefs.all)
        closeWindows()
        val dpi = resources.displayMetrics.densityDpi
        when (req.requestType) {
            android.content.pm.LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> {
                val info = req.shortcutInfo ?: return
                if (!BoardPinRequests.allowed(allow, BoardPinRequests.Kind.SHORTCUT) || info.userHandle != android.os.Process.myUserHandle()) return
                pinWindow.show(shortcuts.name(info), shortcuts.icon(info), {
                    if (runCatching { req.isValid && req.accept() }.getOrDefault(false)) view.addWidget(shortcuts.item(info, shortcutNames()))
                }) {}
            }
            android.content.pm.LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
                val info = req.getAppWidgetProviderInfo(this) ?: return
                if (!BoardPinRequests.allowed(allow, BoardPinRequests.Kind.WIDGET)) return
                pinWindow.show(info.loadLabel(packageManager) ?: "Widget", info.loadPreviewImage(this, dpi) ?: info.loadIcon(this, dpi), {
                    val id = appWidgetHost.allocateAppWidgetId()
                    val bound = runCatching { appWidgetManager.bindAppWidgetIdIfAllowed(id, info.provider) }.getOrDefault(false)
                    if (bound && runCatching { req.accept(Bundle().apply { putInt(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id) }) }.getOrDefault(false)) { widgetForHome = true; pendingWidgetId = id; configureWidget(id) }
                    else appWidgetHost.deleteAppWidgetId(id)
                }) {}
            }
        }
    }

    private fun closeWindows() { pinWindow.hide(); widgetPicker.hide(); widgetBox.hide(); iconPicker.hide(); pagesWindow.hide(); menu.hide(); settings.hide(); folder.hide(); margin.hide(); index.hide() }

    // ---- Quick setup (BoardFirstHome has the rules) ----
    private fun put(values: Map<String, Any?>) {
        val e = prefs.edit()
        for ((k, v) in values) when (v) { null -> e.remove(k); is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is String -> e.putString(k, v) }
        e.apply()
    }

    private fun openQuickSetup(first: Boolean) {
        val all = prefs.all
        val before = BoardFirstHome.snapshot(all) + (if (first) BoardFirstHome.layoutKeys().associateWith { all[it] } else emptyMap())
        val size = BoardFirstHome.Size.values().firstOrNull { it.percent == ((all[BoardFirstHome.SIZE_KEY] as? Int) ?: 100) }
        setup = BoardFirstHomeWindow.Setup(first, settings.getTheme(), size, before)
        if (first) applyFirstHome(null)
        showQuickSetup()
    }

    private fun showQuickSetup() {
        val s = setup ?: return
        quickSetup.show(s, settings.themes, preview = {
            put(BoardFirstHome.writes(it.choices)); view.applyPrefs(); view.invalidate()
            if (it.first) applyFirstHome(it.choices.apps)
            it.choices.theme?.let { t -> if (t != settings.getTheme()) settings.setTheme(t) }        // starts the screen again; the card comes back with it
        }) { done, keep ->
            setup = null
            if (!keep) {
                put(done.before); view.applyPrefs(); loadApps()
                if (settings.getTheme() != done.theme) settings.setTheme(done.theme)
            }
        }
    }

    /** Puts the first home in place: the phone's own apps for calls, messages, web and camera in the dock, common apps first. */
    private fun applyFirstHome(apps: BoardFirstHome.Apps?) {
        fun of(vararg i: Intent) = i.flatMap { x -> listOfNotNull(packageManager.resolveActivity(x, 0)) + packageManager.queryIntentActivities(x, 0) }.map { it.activityInfo.packageName }.distinct()
        fun kind(c: String) = Intent(Intent.ACTION_MAIN).addCategory(c)
        val roles = mapOf(
            BoardFirstHome.Role.PHONE to of(Intent(Intent.ACTION_DIAL)),
            BoardFirstHome.Role.MESSAGES to of(Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:")), kind(Intent.CATEGORY_APP_MESSAGING)),
            BoardFirstHome.Role.BROWSER to of(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)),
            BoardFirstHome.Role.CAMERA to of(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)))
        val common = listOf(of(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)), of(kind(Intent.CATEGORY_APP_CALENDAR)), of(kind(Intent.CATEGORY_APP_CONTACTS)), of(kind(Intent.CATEGORY_APP_EMAIL)),
            of(kind(Intent.CATEGORY_APP_MAPS)), of(kind(Intent.CATEGORY_APP_GALLERY)), of(kind(Intent.CATEGORY_APP_MUSIC)), of(Intent(android.provider.Settings.ACTION_SETTINGS)))
        val plan = BoardFirstHome.plan(roles, common, allApps.sortedBy { it.label.lowercase() }.map { it.pkg }, apps, view.leafSize)
        put(mapOf("pins" to plan.dock.joinToString(","), "order" to BoardFirstHome.order(plan).joinToString(","), BoardPageLayout.SAVED_KEY to null))
        loadApps()
    }

    /** Portrait, landscape or as the system says (Settings, Home screen, Layout, Screen orientation). */
    private fun holdScreen() { val want = BoardHomePadding.orientation(prefs.getString("set:orient", null)); if (requestedOrientation != want) requestedOrientation = want }

    override fun onResume() {
        holdScreen()
        val asked = prefs.getLong(WALL_ASKED, 0L)
        if (asked != 0L) {                                                     // back from the wallpaper picker, maybe after a restart, maybe only for a moment between two of its screens
            val current = BoardWallpaperSource.fromPrefs(prefs.all)
            val next = BoardWallpaperSource.afterPicker(current, prefs.getInt(WALL_BEFORE, -1), systemWallpaperId())
            if (next != current) { prefs.edit().putString(BoardWallpaperSource.KEY, next.label).apply(); applyWallpaperMode(); view.applyPrefs() }
            if (next != current || System.currentTimeMillis() - asked !in 0..WALL_WAIT_MS) prefs.edit().remove(WALL_ASKED).remove(WALL_BEFORE).apply()
        }
        super.onResume()
        applyNight()
        loadApps()
    }
    override fun onStart() { super.onStart(); runCatching { appWidgetHost.startListening() } }
    override fun onStop() { super.onStop(); runCatching { appWidgetHost.stopListening() } }

    // ---- widgets on the home: the saved order says which are shown, "homeWidgets" how big they are ----
    private fun widgetSizes() = BoardFlow.parse(prefs.getString(BoardFlow.KEY, null))
    private fun saveWidgetSizes() {
        val now = view.items.filterIsInstance<WidgetItem>().associate { it.id to it.size }
        prefs.edit().putString(BoardFlow.KEY, BoardFlow.encode(widgetSizes() + now)).apply()
    }

    /** A removed widget is kept until the next start, so Undo can bring it back with what it showed. A layout saved for another fold state keeps its own. */
    private fun forgetRemovedWidgets() {
        val sizes = widgetSizes(); if (sizes.isEmpty()) return
        val used = prefs.all.filterKeys { it != BoardFlow.KEY && it != "widgets" }.values.filterIsInstance<String>().filter { "w:" in it }
        val gone = sizes.keys.filter { id -> used.none { Regex("(^|[^a-z])w:$id([^0-9]|$)").containsMatchIn(it) } }
        if (gone.isEmpty()) return
        gone.forEach { id -> runCatching { appWidgetHost.deleteAppWidgetId(id) } }
        prefs.edit().putString(BoardFlow.KEY, BoardFlow.encode(sizes - gone.toSet())).apply()
    }

    private fun addHomeWidget(info: android.appwidget.AppWidgetProviderInfo) {
        val id = appWidgetHost.allocateAppWidgetId(); pendingWidgetId = id; widgetForHome = true
        if (runCatching { appWidgetManager.bindAppWidgetIdIfAllowed(id, info.provider) }.getOrDefault(false)) { configureWidget(id); return }
        // the first time the system asks whether this launcher may show widgets
        runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider), REQ_BIND)
        }.onFailure { appWidgetHost.deleteAppWidgetId(id) }
    }

    /** Lets the widget ask its own questions first, when it must. */
    private fun configureWidget(id: Int) {
        val info = appWidgetManager.getAppWidgetInfo(id)
        val optional = android.os.Build.VERSION.SDK_INT >= 31 && info != null && info.widgetFeatures and android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info?.configure == null || optional) { finishAddWidget(id); return }
        runCatching { appWidgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIG, null) }.onFailure { finishAddWidget(id) }
    }

    private fun addWidget() {
        widgetForHome = false
        val id = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = id
        runCatching {
            startActivityForResult(
                Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_PICK)
                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id), REQ_PICK
            )
        }.onFailure { appWidgetHost.deleteAppWidgetId(id) }
    }

    @Deprecated("startActivityForResult is fine for the widget flow")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val id = data?.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: pendingWidgetId
        when (requestCode) {
            REQ_BIND -> if (resultCode == RESULT_OK && pendingWidgetId != -1) configureWidget(pendingWidgetId) else appWidgetHost.deleteAppWidgetId(pendingWidgetId)
            REQ_PICK -> if (resultCode == RESULT_OK && id != -1) {
                configureWidget(id)
            } else if (id != -1) appWidgetHost.deleteAppWidgetId(id)
            REQ_CONFIG -> if (resultCode == RESULT_OK && id != -1) finishAddWidget(id) else if (id != -1) appWidgetHost.deleteAppWidgetId(id)
        }
    }

    private fun finishAddWidget(id: Int) {
        if (widgetForHome) {
            val info = appWidgetManager.getAppWidgetInfo(id) ?: return
            val item = WidgetItem(id, info.loadLabel(packageManager) ?: "Widget", view.cellsFor(info.minWidth, info.minHeight))
            prefs.edit().putString(BoardFlow.KEY, BoardFlow.encode(widgetSizes() + (id to item.size))).apply()
            view.addWidget(item); return
        }
        val ids = prefs.getString("widgets", "")!!.split(",").mapNotNull { it.trim().toIntOrNull() }.toMutableList()
        if (!ids.contains(id)) { ids.add(id); prefs.edit().putString("widgets", ids.joinToString(",")).apply() }
        margin.refresh()
    }

    private fun removeWidget(id: Int) {
        val ids = prefs.getString("widgets", "")!!.split(",").mapNotNull { it.trim().toIntOrNull() }.toMutableList()
        ids.remove(id); prefs.edit().putString("widgets", ids.joinToString(",")).apply()
        runCatching { appWidgetHost.deleteAppWidgetId(id) }
        margin.refresh()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        applyNight(); view.invalidate()
    }

    /** Night mode: follow system by default, or honour the "night" pref (system/on/off). */
    private fun applyNight() {
        BoardTheme.night = when (prefs.getString("night", "system")) {
            "on" -> true
            "off" -> false
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        applySystemBars()
    }

    /** Keep the system bars neutral (transparent), and tint their icons to suit the wallpaper —
     *  per the design spec: the launcher owns no status strip, it just sets icon colour. */
    private fun applySystemBars() {
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        val w = BoardTheme.wallBase
        val lum = (w[0] * 0.299 + w[1] * 0.587 + w[2] * 0.114) / 255.0
        val lightBg = lum > 0.6  // bright wallpaper -> use dark icons
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightBg
            isAppearanceLightNavigationBars = lightBg
        }
    }

    private fun pkgTime(pkg: String, updated: Boolean): Long = runCatching {
        val pi = packageManager.getPackageInfo(pkg, 0); if (updated) pi.lastUpdateTime else pi.firstInstallTime
    }.getOrDefault(0L)

    private fun syncPosture() {
        val posture = BoardPostureState.postureFor(resources.configuration.smallestScreenWidthDp, false)
        val saved = BoardPostureState.PostureType.values().associate { BoardPostureState.keyFor(it) to prefs.getString(BoardPostureState.keyFor(it), null) }
        val last = BoardPostureState.parsePosture(prefs.getString(BoardPostureState.LAST_KEY, null))
        val liveOrder = prefs.getString("order", "")!!.split(",").filter { it.isNotBlank() }
        val liveFolders = parseFolders().associate { it.first to it.second }
        val live = BoardPostureState.PostureLayout(liveOrder, liveFolders)
        val edit = prefs.edit()
        if (last == null) {
            for ((key, text) in BoardPostureState.migrationWrites(saved, live)) edit.putString(key, text)
            edit.putString(BoardPostureState.LAST_KEY, posture.name)
        } else if (last != posture) {
            val result = BoardPostureState.switchTo(saved, last, posture, live)
            for ((key, text) in result.writes) edit.putString(key, text)
            edit.putString("order", result.live.order.joinToString(","))
            val folders = org.json.JSONArray()          // one JSON array: joined objects without brackets were unreadable, which lost every folder
            for ((name, pkgs) in result.live.folders) folders.put(org.json.JSONObject().put("name", name).put("pkgs", org.json.JSONArray(pkgs)))
            edit.putString("folders", folders.toString())
            // the pages belong to the posture too
            edit.putString(BoardPageLayout.SAVED_KEY + "_" + last.name, prefs.getString(BoardPageLayout.SAVED_KEY, ""))
            edit.putString(BoardPageLayout.SAVED_KEY, prefs.getString(BoardPageLayout.SAVED_KEY + "_" + posture.name, prefs.getString(BoardPageLayout.SAVED_KEY, "")))
            edit.putString(BoardPostureState.LAST_KEY, posture.name)
            BoardFolders.clearTidyStack()
            view.announceForAccessibility("Layout restored for " + BoardPostureState.label(posture))
        }
        edit.apply()
    }

    private fun refreshIcons() { view.applyPrefs(); view.invalidate(); index.applyLabelPrefs() }

    /** Loads the chosen pack's icons off the main thread; no pack or a gone pack gives theme tiles. */
    private fun applyIconPack() {
        val gen = ++iconGen
        val ctx = applicationContext
        val chosen = BoardIconPackChoice.saved(prefs.getString(BoardIconPackChoice.KEY, null))
        val pkgs = allApps.map { it.pkg }.toList()
        iconExecutor.execute {
            val map = BoardIconPacks.load(ctx, chosen, pkgs)
            runOnUiThread {
                if (gen == iconGen && !isDestroyed) {
                    BoardIconPacks.publish(map)
                    view.invalidate()
                }
            }
        }
    }

    private fun loadApps() {
        syncPosture()
        val pm = packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = pm.queryIntentActivities(main, 0).mapNotNull { ri ->
            val ai = ri.activityInfo ?: return@mapNotNull null
            if (ai.packageName == packageName) return@mapNotNull null
            val cn = ComponentName(ai.packageName, ai.name)
            val label = labelFor(ai.packageName, ri.loadLabel(pm)?.toString() ?: ai.packageName)
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull() ?: return@mapNotNull null
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            BoardApp(label, ai.packageName, icon) { opts ->
                runCatching { startActivity(intent, opts?.toBundle()) }
            }
        }.distinctBy { it.pkg }

        // drawer sort order (Settings > App drawer > Sort apps by)
        val sorted = when (prefs.getString("set:drSort", "A to Z")) {
            "Z to A" -> list.sortedByDescending { it.label.lowercase() }
            "Recently installed" -> list.sortedByDescending { pkgTime(it.pkg, false) }
            "Recently updated" -> list.sortedByDescending { pkgTime(it.pkg, true) }
            else -> list.sortedBy { it.label.lowercase() }
        }

        val hidden = hiddenSet()
        hiddenApps = sorted.filter { it.pkg in hidden }
        allApps = sorted.filter { it.pkg !in hidden }

        // Dock pins resolved first — dock apps are NOT repeated in the home grid (Board model).
        val saved = prefs.getString("pins", "")!!.split(",").filter { it.isNotBlank() }
        val pins = if (saved.isNotEmpty()) saved.mapNotNull { pkg -> allApps.firstOrNull { it.pkg == pkg } }.ifEmpty { pickPins(allApps) } else pickPins(allApps)
        val pinnedPkgs = pins.map { it.pkg }.toSet()
        view.pins = pins

        // Build home items: standalone apps (not pinned, not in a folder) + folders.
        val folders = parseFolders()
        val inFolder = folders.flatMap { it.second }.toSet()
        val items = ArrayList<BoardItem>()
        allApps.filter { it.pkg !in inFolder && it.pkg !in pinnedPkgs }.forEach { items.add(AppItem(it)) }
        // Saved order is read before the folder loop: a folder that is left with one app hands it back to the order.
        var order = prefs.getString("order", "")!!.split(",").filter { it.isNotBlank() }
        val sizes = widgetSizes()
        order.mapNotNull { BoardFlow.idOf(it) }.distinct().forEach { id ->
            val size = sizes[id]; val info = appWidgetManager.getAppWidgetInfo(id)
            if (size != null && info != null) items.add(WidgetItem(id, info.loadLabel(packageManager) ?: "Widget", size))
        }
        val asked = order.filter { it.startsWith(BoardPinRequests.PREFIX) }.distinct()
        if (asked.isNotEmpty()) {
            val known = shortcuts.pinned(); val names = shortcutNames(); val there = asked.filter { t -> BoardPinRequests.parse(t)?.let { shortcuts.installed(it.pkg) } == true }.toSet()
            for (t in BoardPinRequests.kept(asked, known?.keys, there.mapNotNull { BoardPinRequests.parse(it)?.pkg }.toSet())) (known?.get(t)?.let { shortcuts.item(it, names) } ?: shortcuts.placeholder(t, names))?.let { items.add(it) }
        }
        widgetLayer.keepOnly(items.filterIsInstance<WidgetItem>().map { it.id }.toSet())
        val kept = keptFolders()
        val counts = HashMap<String, Int>()
        val tidied = ArrayList<Pair<String, String>>()
        for ((name, pkgs) in folders) {
            val apps = pkgs.mapNotNull { p -> allApps.firstOrNull { it.pkg == p } }.toMutableList()
            countFolder(counts, name, apps.size)
            if (BoardFolders.staysFolder(apps.size)) items.add(FolderItem(name, apps))
            else if (BoardTidy.keepsSingle(apps.size, name, kept)) items.add(FolderItem(name, apps))
            else apps.forEach {
                if (it.pkg !in pinnedPkgs) {
                    items.add(AppItem(it)); order = BoardFolders.reorder(order, name, it.pkg)
                    if (BoardTidy.justTidied(shownCounts[name] ?: 0, apps.size)) tidied.add(name to it.pkg)
                }
            }
        }
        val byToken = items.associateBy { tokenOf(it) }
        val ordered = ArrayList<BoardItem>()
        for (t in order) byToken[t]?.let { if (!ordered.contains(it)) ordered.add(it) }
        val addsNew = order.isEmpty() || BoardFirstHome.addsNew(prefs.all)       // off: an app that is not on the home yet stays in the drawer
        items.forEach { if (!ordered.contains(it) && (addsNew || it !is AppItem)) ordered.add(it) }
        view.applyPrefs()                                // the size of the grid is needed to cut the pages
        placeItems(ordered)
        syncPages()
        view.showLabels = prefs.getBoolean("labels", true)
        view.badgesEnabled = prefs.getBoolean("badges", true)
        view.applyPrefs()
        view.invalidate()
        folderCountsChanged(counts)
        if (tidied.isNotEmpty()) offerTidyUndo(tidied)
        else if (tidyOffer.any { (counts[it.first] ?: 1) != 1 }) { tidyOffer = emptyList(); undoBar.close() }
        applyIconPack()
    }

    /** Puts the tiles on their saved pages, cut for the chosen number of rows and columns. The saved pages stay, so a bigger grid brings them back. */
    private fun placeItems(all: List<BoardItem>) {
        val unplaced = all.toMutableList()
        view.showLeaves(BoardPageLayout.pagesFromSaved(prefs.getString(BoardPageLayout.SAVED_KEY, null), all.map { tokenOf(it) }, view.leafSize) { true }
            .map { leaf -> leaf.mapNotNull { t -> unplaced.firstOrNull { tokenOf(it) == t }?.also { hit -> unplaced.removeAll { it === hit } } } })
    }

    // ---- folder tidy: a folder left with one app becomes that app, with an Undo ----
    private fun keptFolders(): Set<String> = BoardTidy.parseKept(prefs.getString(BoardTidy.KEEP_KEY, "")!!)
    private fun saveKept(kept: Set<String>) = prefs.edit().putString(BoardTidy.KEEP_KEY, BoardTidy.saveKept(kept)).apply()

    /** New folders share a default name. The smallest one counts, so a full namesake never hides a one-app folder. */
    private fun countFolder(counts: MutableMap<String, Int>, name: String, apps: Int) { counts[name] = minOf(counts[name] ?: apps, apps) }

    /** Remembers what is shown, and forgets the keep choice of folders that are full again or gone. */
    private fun folderCountsChanged(counts: Map<String, Int>) {
        val kept = keptFolders(); val stillKept = BoardTidy.pruneKept(kept, counts)
        if (stillKept != kept) saveKept(stillKept)
        shownCounts = counts
    }

    private fun offerTidyUndo(tidied: List<Pair<String, String>>) {
        if (recording) return                 // taken out by hand: BoardFolders holds the undo step, takeOut() shows the bar
        BoardFolders.clearTidyStack()         // one bar, one meaning
        tidyOffer = tidied
        tidyFolders = prefs.getString("folders", "") ?: ""
        view.items.firstOrNull { it is AppItem && it.app.pkg == tidied.first().second }?.let { view.startTidy(it, true) }
        showTidyBar(if (tidied.size == 1) "Folder \"${tidied.first().first}\" tidied" else "${tidied.size} folders tidied")
    }

    /** The one undo bar: centred in the last leaf, so it covers no rail and never lies across the fold. */
    private fun showTidyBar(text: String) {
        barText = text
        view.undoBarLeaf(barLeaf)
        val side = ((view.width - barLeaf.width()) / 2f).roundToInt().coerceAtLeast(0)
        (undoBar.layoutParams as android.widget.FrameLayout.LayoutParams).apply { leftMargin = side; rightMargin = side }
        undoBar.translationX = barLeaf.centerX() - view.width / 2f
        undoBar.show(text, "Undo", BoardTheme.paper, (view.height - barLeaf.bottom).roundToInt().coerceAtLeast(0)) { undoTidy() }
    }

    private fun showUndoBar() {
        val last = BoardFolders.getTidyStack().lastOrNull() ?: return
        showTidyBar("Folder \"${last.folderId}\" tidied")
    }

    /** Forgets every undo step and hides the bar; the home is not changed. */
    private fun closeUndo() {
        BoardFolders.clearTidyStack()
        if (tidyOffer.isNotEmpty() || barText.isNotEmpty()) { tidyOffer = emptyList(); barText = ""; undoBar.close() }
    }

    // ---- taking an app out of a folder by hand: each tidy is its own undo step (BoardFolders) ----
    private fun savedFolders(): org.json.JSONArray? {
        val raw = prefs.getString("folders", "") ?: ""
        return if (raw.isBlank()) org.json.JSONArray() else runCatching { org.json.JSONArray(raw) }.getOrNull()
    }

    /**
     * Gives BoardFolders the saved folders and the order on screen. Only the folder that is changed keeps its name as
     * key and token: new folders share a default name, and a namesake must never be merged or dropped.
     */
    private fun loadTidyState(name: String, pkg: String, focus: FolderItem?, extra: String? = null, at: Int = 0) {
        val folders = LinkedHashMap<String, List<String>>()
        tidyEntry = -1
        parseFolders().forEachIndexed { i, (n, pkgs) ->
            if (tidyEntry < 0 && n == name && pkg in pkgs) { tidyEntry = i; folders[n] = pkgs } else folders[n + OTHER + i] = pkgs
        }
        val order = view.items.map { if (it is FolderItem && it !== focus) tokenOf(it) + OTHER else tokenOf(it) }.toMutableList()
        if (extra != null) order.add(at.coerceIn(0, order.size), extra)
        // a pinned app still shows inside its folder, so only apps that are hidden or gone do not count
        val shown = allApps.map { it.pkg }.toSet()
        BoardFolders.load(folders, order, folders.values.flatten().filter { it !in shown }.toSet())
    }

    /** Writes the changed folder and the order in one edit. Every other saved folder stays as it is. */
    private fun saveTidyState(name: String) {
        val saved = savedFolders() ?: return
        val pkgs = BoardFolders.folders()[name]
        if (pkgs != null) {
            if (tidyEntry in 0 until saved.length()) saved.getJSONObject(tidyEntry).put("pkgs", org.json.JSONArray(pkgs))
            else saved.put(org.json.JSONObject().put("name", name).put("pkgs", org.json.JSONArray(pkgs)))
        }
        prefs.edit()
            .putString("folders", saved.toString())
            .putString("order", BoardFolders.order().joinToString(",") { it.substringBefore(OTHER) })
            .apply()
    }

    /** An app carried out of the folder window was dropped on the home, at this place in the items. */
    private fun takeOut(f: FolderItem, app: BoardApp, at: Int) {
        if (savedFolders() == null) return                       // unreadable save: change nothing
        val before = FolderItem(f.name, f.apps.toMutableList())
        val snapshot = snapshotLayout()
        // Steps stay in the list while the bar shows and for 10 s after the last one: time to open the next folder.
        val now = android.os.SystemClock.uptimeMillis()
        if (!undoBar.isOpen && now - tidyAt > STEP_MS) BoardFolders.clearTidyStack()
        loadTidyState(f.name, app.pkg, f, "a:" + app.pkg, at)
        if (tidyEntry < 0) return
        val tidied = BoardFolders.removeApp(f.name, app.pkg)
        saveTidyState(f.name)
        recording = tidied
        loadApps()
        recording = false
        if (!tidied) { undoSnapshot = snapshot; showUndo(); keepSnackVisible(); return }
        tidyOffer = emptyList()
        tidyAt = now
        val left = BoardFolders.getTidyStack().lastOrNull()?.tileApp
        (view.items.firstOrNull { it is AppItem && it.app.pkg == left } as? AppItem)?.let { view.playTidy(it, before, false) }
        showUndoBar()
    }

    /** Opens the folder window. It only launches apps, so holding an app there is watched here and carried by the home view. */
    @android.annotation.SuppressLint("ClickableViewAccessibility")   // taps stay with the grid; this only adds the hold
    private fun showFolder(f: FolderItem) {
        folder.show(f)
        val grid = folderGrid(root, f) ?: return
        var scrim: android.view.View = grid
        while (scrim.parent !== root) scrim = scrim.parent as? android.view.View ?: return
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        val at = IntArray(2)
        var downX = 0f; var downY = 0f; var carried = false
        val pick = Runnable {
            val app = folderAppAt(grid, downX, downY) ?: return@Runnable
            carried = true
            grid.parent?.requestDisallowInterceptTouchEvent(true)
            scrim.alpha = 0f                                      // the home shows while the app is carried
            grid.getLocationOnScreen(at); val gx = at[0]; val gy = at[1]
            view.getLocationOnScreen(at)
            view.startFolderDrag(f, app, downX + gx - at[0], downY + gy - at[1])
        }
        grid.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { carried = false; downX = e.x; downY = e.y; grid.postDelayed(pick, 420) }
                android.view.MotionEvent.ACTION_MOVE ->
                    if (carried) { view.getLocationOnScreen(at); view.moveFolderDrag(e.rawX - at[0], e.rawY - at[1]) }
                    else if (kotlin.math.hypot(e.x - downX, e.y - downY) > slop) grid.removeCallbacks(pick)
                android.view.MotionEvent.ACTION_UP -> {
                    grid.removeCallbacks(pick)
                    if (carried) {
                        scrim.visibility = android.view.View.GONE; folder.hide()
                        view.getLocationOnScreen(at); view.endFolderDrag(e.rawX - at[0], e.rawY - at[1], true)
                    }
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    grid.removeCallbacks(pick)
                    if (carried) { scrim.alpha = 1f; view.endFolderDrag(0f, 0f, false) }
                }
            }
            carried
        }
    }

    private fun folderGrid(v: android.view.View, f: FolderItem): BoardFolder.Grid? {
        if (v is BoardFolder.Grid) return v.takeIf { it.folder === f }
        if (v is android.view.ViewGroup) for (i in v.childCount - 1 downTo 0) folderGrid(v.getChildAt(i), f)?.let { return it }
        return null
    }

    /** The app under a point of the folder grid: 96 x 92 dp cells, centred, 6 dp from the top, as BoardFolder draws them. */
    private fun folderAppAt(grid: BoardFolder.Grid, x: Float, y: Float): BoardApp? = grid.appAt(x, y)

    /** With a side rail both messages sit at the bottom edge: the tidy bar moves up, so each Undo can be reached. */
    private fun keepSnackVisible() {
        val snack = snackView ?: return
        if (barText.isEmpty() || !undoBar.isOpen) return
        snack.post {
            val lp = undoBar.layoutParams as android.widget.FrameLayout.LayoutParams
            val clear = root.height - snack.top + (8 * resources.displayMetrics.density).roundToInt()
            if (snack === snackView && lp.bottomMargin < clear) { lp.bottomMargin = clear; undoBar.layoutParams = lp }
        }
    }

    /** Undo on the bar: the most recent folder taken apart by hand comes back; earlier ones wait for their turn. */
    private fun undoTidy() {
        val last = BoardFolders.getTidyStack().lastOrNull()
        if (last == null) { undoOffer(); return }
        if (savedFolders() == null) return
        val tile = view.items.firstOrNull { it is AppItem && it.app.pkg == last.tileApp } as? AppItem
        loadTidyState(last.folderId, last.tileApp, folderWith(last.folderId, last.tileApp))
        val done = BoardFolders.undoLastTidy()
        if (done) {
            saveTidyState(last.folderId)     // saved at once, the motion follows
            loadApps()
            val back = folderWith(last.folderId, last.tileApp)
            if (tile != null && back != null) view.playTidy(tile, back, true)
        }
        tidyAt = android.os.SystemClock.uptimeMillis()
        if (BoardFolders.getTidyStack().isNotEmpty()) showUndoBar() else { barText = ""; undoBar.close() }
    }

    /** Brings folders back that were tidied because an app was hidden or removed. Everything changed since then stays. */
    private fun undoOffer() {
        val offer = tidyOffer
        if (offer.isEmpty()) return
        tidyOffer = emptyList(); barText = ""; undoBar.close()
        val raw = prefs.getString("folders", "") ?: ""
        val saved = if (raw.isBlank()) org.json.JSONArray() else runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return
        val before = runCatching { org.json.JSONArray(tidyFolders) }.getOrDefault(org.json.JSONArray())
        fun entries(a: org.json.JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
        fun pkgs(o: org.json.JSONObject) = o.getJSONArray("pkgs").let { p -> (0 until p.length()).map { p.getString(it) } }
        var order = prefs.getString("order", "")!!.split(",").filter { it.isNotBlank() }
        val kept = keptFolders().toMutableSet()
        for ((name, pkg) in offer) {
            val holder = entries(saved).firstOrNull { pkg in pkgs(it) }
            if (holder == null) {
                val old = entries(before).firstOrNull { it.getString("name") == name && pkg in pkgs(it) } ?: continue
                val placed = entries(saved).flatMap { pkgs(it) }.toSet()   // apps that found another folder stay there
                saved.put(org.json.JSONObject(old.toString()).put("pkgs", org.json.JSONArray(pkgs(old).filter { it !in placed })))
            } else if (holder.getString("name") != name) continue          // the app itself was moved to another folder
            order = BoardTidy.restoreOrder(order, name, pkg)
            kept.add(name)
        }
        prefs.edit().putString("folders", saved.toString()).putString("order", order.joinToString(",")).apply()
        saveKept(kept)
        loadApps()
        folderWith(offer.first().first, offer.first().second)?.let { view.startTidy(it, false) }
    }

    private fun folderWith(name: String, pkg: String): FolderItem? =
        view.items.filterIsInstance<FolderItem>().firstOrNull { f -> f.name == name && f.apps.any { it.pkg == pkg } }

    /** An app dropped on a leaf that was just tidied goes into the old folder, while Undo is offered. */
    private fun reopenTidied(target: BoardApp): FolderItem? {
        if (!undoBar.isOpen) return null
        val last = BoardFolders.getTidyStack().lastOrNull()
        val name = (if (last != null) last.folderId.takeIf { last.tileApp == target.pkg }
                    else tidyOffer.firstOrNull { it.second == target.pkg }?.first) ?: return null
        undoTidy()
        return folderWith(name, target.pkg)
    }

    private fun renameFolder(f: FolderItem, name: String) {
        // only a one-app folder can be a kept one; a full namesake must not take the choice with it
        if (!BoardFolders.staysFolder(f.apps.size)) saveKept(BoardTidy.renameKept(keptFolders(), f.name, name))
        f.name = name
        saveFolders()
    }

    private fun currentPins(): MutableList<String> {
        val saved = prefs.getString("pins", "")!!.split(",").filter { it.isNotBlank() }.toMutableList()
        return if (saved.isNotEmpty()) saved else pickPins(allApps).map { it.pkg }.toMutableList()
    }
    private fun pinApp(app: BoardApp) {
        val set = currentPins()
        if (!set.contains(app.pkg)) { set.add(app.pkg); prefs.edit().putString("pins", set.joinToString(",")).apply(); loadApps() }
    }
    private fun unpinApp(app: BoardApp) {
        val set = currentPins()
        if (set.remove(app.pkg)) { prefs.edit().putString("pins", set.joinToString(",")).apply(); loadApps() }
    }

    private fun parseFolders(): List<Pair<String, List<String>>> {
        val raw = prefs.getString("folders", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val pkgs = o.getJSONArray("pkgs").let { p -> (0 until p.length()).map { p.getString(it) } }
                o.getString("name") to pkgs
            }
        }.getOrDefault(emptyList())
    }

    /** An app's own shortcuts (dynamic + manifest + pinned), available while Board is the default home. */
    private fun shortcutsFor(pkg: String): List<Pair<String, () -> Unit>> {
        val la = getSystemService(android.content.pm.LauncherApps::class.java) ?: return emptyList()
        if (!la.hasShortcutHostPermission()) return emptyList()
        return runCatching {
            val q = android.content.pm.LauncherApps.ShortcutQuery()
                .setPackage(pkg)
                .setQueryFlags(
                    android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            la.getShortcuts(q, android.os.Process.myUserHandle()).orEmpty()
                .filter { it.isEnabled }
                .take(4)
                .map { si ->
                    (si.shortLabel ?: si.longLabel ?: "").toString() to {
                        runCatching { la.startShortcut(si, null, null) }; Unit
                    }
                }
        }.getOrDefault(emptyList())
    }

    // ---- undo (spec commit/undo) ----
    private var undoSnapshot: String? = null
    private var snackView: android.view.View? = null
    private val snackHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun snapshotLayout(): String = org.json.JSONObject()
        .put("folders", prefs.getString("folders", ""))
        .put("order", prefs.getString("order", ""))
        .put("pages", prefs.getString(BoardPageLayout.SAVED_KEY, ""))
        .put("pins", prefs.getString("pins", "")).toString()

    /** Puts back a home layout taken with [snapshotLayout]. */
    private fun applySnapshot(s: String) {
        runCatching {
            val o = org.json.JSONObject(s)
            prefs.edit().putString("folders", o.optString("folders")).putString("order", o.optString("order")).putString("pins", o.optString("pins"))
                .putString(BoardPageLayout.SAVED_KEY, o.optString("pages")).apply()
            closeUndo()      // the undo steps belong to the layout that was just replaced
            loadApps()
        }
    }

    private fun showUndo() {
        snackHandler.removeCallbacksAndMessages(null)
        snackView?.let { root.removeView(it) }
        val chic = runCatching { android.graphics.Typeface.createFromAsset(assets, BoardThemes.fontAsset()) }.getOrNull()
        val d = resources.displayMetrics.density; fun dpi(v: Int) = (v * d).toInt()
        val pill = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dpi(16), dpi(10), dpi(10), dpi(10))
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                android.graphics.drawable.GradientDrawable().apply { setColor(android.graphics.Color.BLACK) },
                android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), android.graphics.Color.BLACK) }
            )).apply { setLayerInset(0, dpi(3), dpi(3), 0, 0); setLayerInset(1, 0, 0, dpi(3), dpi(3)) }
        }
        pill.addView(android.widget.TextView(this).apply { text = "Layout changed"; typeface = chic; textSize = 13f; setTextColor(BoardTheme.ink) })
        pill.addView(android.widget.TextView(this).apply {
            text = "Undo"; typeface = chic; textSize = 13f; setTextColor(BoardTheme.rubric)
            setPadding(dpi(16), dpi(4), dpi(8), dpi(4))
            setOnClickListener {
                undoSnapshot?.let { s -> applySnapshot(s) }
                snackHandler.removeCallbacksAndMessages(null); snackView?.let { root.removeView(it) }; snackView = null
            }
        })
        val lp = android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL; lp.bottomMargin = dpi(40)
        root.addView(pill, lp); snackView = pill
        pill.post { growHitArea(pill, pill.getChildAt(1), d) }   // Undo text keeps its look, its hit area grows to 48 dp
        snackHandler.postDelayed({ snackView?.let { root.removeView(it) }; snackView = null }, 4000)
    }

    /** Gives [child] a touch area of at least [BoardA11yTargets.MIN_TARGET_DP] inside [parent], grown around its centre; how it is drawn stays the same. */
    private fun growHitArea(parent: android.view.View, child: android.view.View?, density: Float) {
        child ?: return
        val r = android.graphics.Rect(); child.getHitRect(r)
        val min = BoardA11yTargets.minPx(density).toInt()
        if (r.width() < min) { val e = min - r.width(); r.left -= e / 2; r.right += e - e / 2 }
        if (r.height() < min) { val e = min - r.height(); r.top -= e / 2; r.bottom += e - e / 2 }
        parent.touchDelegate = android.view.TouchDelegate(r, child)
    }

    // ---- custom labels (rename) ----
    private fun customLabels(): org.json.JSONObject = runCatching { org.json.JSONObject(prefs.getString("clabels", "") ?: "") }.getOrDefault(org.json.JSONObject())
    private fun labelFor(pkg: String, def: String): String = customLabels().optString(pkg, "").ifBlank { def }
    private fun setCustomLabel(pkg: String, label: String) {
        val o = customLabels(); if (label.isBlank()) o.remove(pkg) else o.put(pkg, label)
        prefs.edit().putString("clabels", o.toString()).apply()
    }

    // ---- hidden apps ----
    private fun hiddenSet(): Set<String> = prefs.getString("hidden", "")!!.split(",").filter { it.isNotBlank() }.toSet()
    private fun setHidden(pkg: String, hide: Boolean) {
        val s = hiddenSet().toMutableSet(); if (hide) s.add(pkg) else s.remove(pkg)
        prefs.edit().putString("hidden", s.joinToString(",")).apply()
    }

    private fun tokenOf(it: BoardItem) = when (it) { is AppItem -> "a:" + it.app.pkg; is FolderItem -> "f:" + it.name; is WidgetItem -> BoardFlow.token(it.id); is ShortcutItem -> it.token }

    private fun resetHome() {
        prefs.edit().remove("folders").remove("order").remove(BoardPageLayout.SAVED_KEY).apply()
        closeUndo()
        loadApps()
        android.widget.Toast.makeText(this, "Home layout reset", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun backupFile() = java.io.File(getExternalFilesDir(null), "board-backup.json")

    private fun backupLayout() {
        val o = org.json.JSONObject()
        o.put("pins", prefs.getString("pins", ""))
        o.put("folders", prefs.getString("folders", ""))
        o.put("order", prefs.getString("order", ""))
        o.put("pages", prefs.getString(BoardPageLayout.SAVED_KEY, ""))
        o.put("night", prefs.getString("night", "system"))
        o.put("labels", prefs.getBoolean("labels", true))
        runCatching { backupFile().writeText(o.toString()) }
            .onSuccess { android.widget.Toast.makeText(this, "Backed up to ${backupFile().name}", android.widget.Toast.LENGTH_LONG).show() }
            .onFailure { android.widget.Toast.makeText(this, "Backup failed", android.widget.Toast.LENGTH_SHORT).show() }
    }

    private fun restoreLayout() {
        val f = backupFile()
        if (!f.exists()) { android.widget.Toast.makeText(this, "No backup found", android.widget.Toast.LENGTH_SHORT).show(); return }
        runCatching {
            val o = org.json.JSONObject(f.readText())
            prefs.edit()
                .putString("pins", o.optString("pins"))
                .putString("folders", o.optString("folders"))
                .putString("order", o.optString("order"))
                .putString(BoardPageLayout.SAVED_KEY, o.optString("pages"))
                .putString("night", o.optString("night", "system"))
                .putBoolean("labels", o.optBoolean("labels", true))
                .apply()
            closeUndo(); applyNight(); loadApps(); view.invalidate()
            android.widget.Toast.makeText(this, "Layout restored", android.widget.Toast.LENGTH_SHORT).show()
        }.onFailure { android.widget.Toast.makeText(this, "Restore failed", android.widget.Toast.LENGTH_SHORT).show() }
    }

    private fun saveFolders() {
        val arr = org.json.JSONArray()
        view.items.filterIsInstance<FolderItem>().forEach { f ->
            arr.put(org.json.JSONObject().put("name", f.name).put("pkgs", org.json.JSONArray(f.apps.map { it.pkg })))
        }
        prefs.edit()
            .putString("folders", arr.toString())
            .putString("order", view.items.joinToString(",") { tokenOf(it) })
            .putString(BoardPageLayout.SAVED_KEY, savedPages())
            .apply()
        val counts = HashMap<String, Int>()
        view.items.filterIsInstance<FolderItem>().forEach { countFolder(counts, it.name, it.apps.size) }
        folderCountsChanged(counts)
    }

    /** Dock pins: prefer common roles, otherwise the first few apps. */
    private fun pickPins(all: List<BoardApp>): List<BoardApp> {
        val wants = listOf("phone", "dialer", "message", "chat", "chrome", "browser", "camera", "mail", "gmail")
        val chosen = LinkedHashMap<String, BoardApp>()
        for (w in wants) {
            val m = all.firstOrNull { it.label.lowercase().contains(w) || it.pkg.lowercase().contains(w) }
            if (m != null && !chosen.containsKey(m.pkg)) chosen[m.pkg] = m
            if (chosen.size >= 4) break
        }
        if (chosen.size < 4) for (a in all) { if (!chosen.containsKey(a.pkg)) chosen[a.pkg] = a; if (chosen.size >= 4) break }
        return chosen.values.toList()
    }

    /** Does what is chosen for a gesture in Settings, Gestures and inputs. */
    private fun runGesture(g: BoardGestureActions.Gesture) {
        when (BoardGestureActions.parse(prefs.getString(g.prefKey, null), g)) {
            BoardGestureActions.Action.NONE -> {}
            BoardGestureActions.Action.DRAWER -> index.show(allApps)
            BoardGestureActions.Action.SEARCH -> index.show(allApps, focusSearch = true)
            BoardGestureActions.Action.NOTIFICATIONS -> view.expandShade(false)
            BoardGestureActions.Action.QUICK_SETTINGS -> view.expandShade(true)
            BoardGestureActions.Action.PAGES -> pagesWindow.open(pageOwner)
            BoardGestureActions.Action.EDIT -> startEdit(null)
            BoardGestureActions.Action.SETTINGS -> settings.show()
            BoardGestureActions.Action.NIGHT -> settings.setNight(if (BoardTheme.night) "off" else "on")
            BoardGestureActions.Action.NEXT_PAGE -> view.turnPage(1)
            BoardGestureActions.Action.PREVIOUS_PAGE -> view.turnPage(-1)
            BoardGestureActions.Action.VOICE -> runCatching { startActivity(Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            BoardGestureActions.Action.OPEN_APP -> prefs.getString(g.appKey, null)?.let { pkg -> allApps.firstOrNull { it.pkg == pkg }?.launch?.invoke(null) }
        }
    }

    private val systemKinds = HashMap<String, Int>()
    /** The drawer category of an app: the own choice, else what its name or the system says. */
    private fun categoryOf(pkg: String): String {
        val kind = systemKinds.getOrPut(pkg) { runCatching { packageManager.getApplicationInfo(pkg, 0).category }.getOrDefault(-1) }
        return BoardDrawerCategories.getCategory(pkg, BoardDrawerCategories.guess(pkg, kind), BoardDrawerCategories.parseOverrides(prefs.getString(BoardDrawerCategories.KEY, null)))
    }

    // ---- edit mode: select several tiles, move them together or make a folder ----
    private fun startEdit(first: BoardApp?) {
        if (prefs.getBoolean("set:lock", false)) { android.widget.Toast.makeText(this, "The home screen is locked in Settings", android.widget.Toast.LENGTH_SHORT).show(); return }
        if (!view.edit.isActive) view.edit.toggleActive()
        view.items.firstOrNull { it is AppItem && it.app.pkg == first?.pkg }?.let { view.edit.select(view.tokenOf(it)) }
        showEditBar(); view.invalidate()
    }
    private fun endEdit(): Boolean {
        if (!view.edit.isActive) return false
        view.edit.toggleActive(); editBar.hide(); view.invalidate(); return true
    }
    private fun showEditBar() {
        val e = view.edit; if (!e.isActive) { editBar.hide(); return }
        e.keepOnly(view.items.map { view.tokenOf(it) }.toSet())
        editBar.show(e.selected.size, BoardEditMode.canFolder(e.selected), e.canUndo(), (view.navDp * resources.displayMetrics.density).toInt(),
            onMove = { view.moveSelectionHere() }, onFolder = { view.folderSelection() },
            onUndo = { e.undo()?.firstOrNull()?.let { applySnapshot(it) }; showEditBar() }, onDone = { endEdit() })
    }

    private fun savedPages(): String = BoardPageLayout.encode(view.leafItems().map { leaf -> leaf.map { tokenOf(it) } })

    /** The Pages window works on whole pages: one leaf each on a small screen, two on a wide one. */
    private val pageOwner = object : BoardPagesWindow.Owner {
        private var deletedAt = -1; private var defaultBefore = 0
        private fun groups() = BoardPageLayout.grouped(view.leafItems().map { leaf -> leaf.map { tokenOf(it) } }, view.leavesPerPage)
        private fun save(g: List<List<List<String>>>, default: Int) {
            val leaves = g.flatten()
            prefs.edit().putString("order", leaves.flatten().joinToString(",")).putString(BoardPageLayout.SAVED_KEY, BoardPageLayout.encode(leaves))
                .putInt(BoardPageManager.DEFAULT_KEY, BoardPageLayout.clampDefault(default, g.size)).apply()
            loadApps()
        }
        override fun pages() = groups().let { g -> g.mapIndexed { i, p -> BoardPagesWindow.Page(p.sumOf { it.size }, i == pages.defaultPage, BoardPageLayout.canDelete(g.map { it.flatten() }, i)) } }
        override fun addPage() { val g = groups(); save(g + listOf(List(view.leavesPerPage) { emptyList<String>() }), pages.defaultPage) }
        override fun move(from: Int, to: Int) = save(BoardPageLayout.swap(groups(), from, to), BoardPageLayout.defaultAfterMove(pages.defaultPage, from, to))
        override fun setDefault(index: Int) = save(groups(), index)
        override fun delete(index: Int) {
            val g = groups(); if (!BoardPageLayout.canDelete(g.map { it.flatten() }, index)) return
            deletedAt = index; defaultBefore = pages.defaultPage
            save(g.filterIndexed { i, _ -> i != index }, BoardPageLayout.defaultAfterDelete(defaultBefore, index))
        }
        override fun undoDelete() {
            if (deletedAt < 0) return
            val g = groups().toMutableList(); g.add(deletedAt.coerceIn(0, g.size), List(view.leavesPerPage) { emptyList() }); deletedAt = -1
            save(g, defaultBefore)
        }
    }

    /** Keeps the page manager in step with the pages the layout makes; Home goes to its default page. */
    private fun syncPages() {
        if (view.width == 0) { view.post { syncPages() }; return }        // how many leaves a page shows is known after the first layout
        pages.syncCount(view.pageCount)
        pages.setDefaultPage(BoardPageManager.loadDefault(prefs))
        view.defaultPage = pages.defaultPage
        if (!shownDefault) { shownDefault = true; view.goToDefaultPage() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePin(intent)
        if (!intent.hasCategory(Intent.CATEGORY_HOME)) return
        // Home pressed: skip setup if open, close other windows, or go to default page
        if (quickSetup.isOpen) { quickSetup.skip(); return }
        val open = pinWindow.isOpen || widgetPicker.isOpen || widgetBox.isOpen || iconPicker.isOpen || pagesWindow.isOpen || menu.isOpen || settings.isOpen || folder.isOpen || margin.isOpen || index.isOpen
        if (endEdit()) return
        if (open) closeWindows() else view.goToDefaultPage()
    }

    @Deprecated("home stays put")
    override fun onBackPressed() {
        when {
            menu.isOpen -> menu.hide()
            quickSetup.isOpen -> quickSetup.back()
            pinWindow.isOpen -> pinWindow.hide()
            widgetBox.isOpen -> widgetBox.hide()
            widgetPicker.isOpen -> widgetPicker.hide()
            iconPicker.isOpen -> iconPicker.hide()
            pagesWindow.isOpen -> pagesWindow.hide()
            view.edit.isActive -> endEdit()
            settings.isOpen -> settings.back()
            folder.isOpen -> folder.hide()
            margin.isOpen -> margin.hide()
            index.isOpen -> index.hide()
            else -> { /* home: ignore back */ }
        }
    }

    companion object {
        private const val REQ_PICK = 9101; private const val REQ_CONFIG = 9102; /** The card opens by itself on a new phone only when the owner says so (plan/owner-questions.md). */
private const val OPENS_ON_FIRST_START = false
/** The running quick setup; a new theme starts the screen again in the middle of it. */
private var setup: BoardFirstHomeWindow.Setup? = null
private const val WALL_BEFORE = "wallBefore"; private const val WALL_ASKED = "wallAsked"; private const val WALL_WAIT_MS = 10 * 60_000L
private const val REQ_BIND = 9103; private const val SHORTCUT_NAMES = "shortcutNames"
        private const val STEP_MS = 10_000L
        private const val OTHER = "\u0000"   // marks folders that a tidy step must not touch; never saved
    }
}

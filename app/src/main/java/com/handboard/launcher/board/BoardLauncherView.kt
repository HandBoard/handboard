package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** An installed app placed on the home. launch() takes optional scale-up options from the tile bounds. */
data class BoardApp(val label: String, val pkg: String, val icon: Drawable, val launch: (android.app.ActivityOptions?) -> Unit)

/** A home item: a single app or a folder of apps. */
sealed class BoardItem { abstract val label: String }
class AppItem(val app: BoardApp) : BoardItem() { override val label get() = app.label }
class FolderItem(var name: String, val apps: MutableList<BoardApp>) : BoardItem() { override val label get() = name }

/**
 * The real Board home: dithered wallpaper, paged 4x5 leaves of app/folder tiles, the cream rail dock +
 * A-Z, tap-to-launch, press-invert, spring paging, and drag (hold 420ms) to make folders / reorder.
 */
class BoardLauncherView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Number) = v.toFloat() * density
    private val px1 = 1f
    private val slop = dp(12)
    var navDp: Int = 32

    private val paper get() = BoardTheme.paper
    private val case get() = BoardTheme.case
    private val hiTok get() = BoardTheme.hi
    private val loTok get() = BoardTheme.lo
    private val ink get() = BoardTheme.ink
    private val halo get() = BoardTheme.halo
    private val line = BoardTheme.line

    private val uiFont = runCatching { Typeface.createFromAsset(context.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = uiFont }
    private val wallPaint = Paint().apply { isFilterBitmap = false }

    var items: List<BoardItem> = emptyList()
        set(v) {
            field = v
            // tiles that are still there keep their leaf (and empty leaves stay); a new set of tiles is cut from the start
            val at = java.util.IdentityHashMap<BoardItem, Int>(); leaves.forEachIndexed { i, l -> l.forEach { at[it] = i } }
            leaves = if (v.isNotEmpty() && v.all { it in at }) leaves.indices.map { i -> v.filter { at[it] == i } } else v.chunked(leafSize)
            if (page >= screens) page = 0; invalidate()
        }

    /** Shows the home with these leaves (at most 20 tiles each; empty ones stay as empty pages). */
    fun showLeaves(v: List<List<BoardItem>>) { leaves = BoardPageLayout.fit(v.map { l -> BoardFlow.widgetsFirst(l, gridCols, gridRows) { sizeOf(it) } }) { fitsLeaf(it) }; items = leaves.flatten() }

    /** The leaves shown now, for saving. */
    fun leafItems(): List<List<BoardItem>> = leaves
    var pins: List<BoardApp> = emptyList()
    var onAz: () -> Unit = {}
    var onGesture: (BoardGestureActions.Gesture) -> Unit = {}
    /** A finger starts to pull up. True when that opens the drawer, which then follows: onDrawerPull with px gone up, onDrawerLet with px per second. */
    var onDrawerStart: () -> Boolean = { false }
    var onDrawerPull: (Float) -> Unit = {}
    var onDrawerLet: (Float) -> Unit = {}
    private var pullsDrawer = false
    // ---- a swipe up or down on one icon (Settings, Home icons, Icon gestures; BoardIconSwipe has the rules) ----
    /** The app, what was chosen for that way, and where on the screen. */
    var onIconSwipe: (BoardApp, BoardIconSwipe.Action, Float, Float) -> Unit = { _, _, _, _ -> }
    private var iconUp = BoardIconSwipe.Action.NONE; private var iconDown = BoardIconSwipe.Action.NONE
    private var swiped: BoardApp? = null; private var swipeWay = 0; private var iconLift = 0f; private var liftApp: BoardApp? = null
    /** Takes the finger when something is chosen for this way on an app. */
    private fun startIconSwipe(dx: Float, dy: Float): Boolean {
        val app = downHit?.app ?: return false
        if (edit.isActive || !BoardIconSwipe.claims(iconUp) && !BoardIconSwipe.claims(iconDown)) return false
        val way = BoardIconSwipe.direction(dx, dy, slop.toFloat() / 2)
        if (!BoardIconSwipe.claims(BoardIconSwipe.forSwipe(iconUp, iconDown, way))) return false
        swiped = app; liftApp = app; swipeWay = way; return true
    }
    private fun endIconSwipe(dy: Float, speed: Float, x: Float, y: Float, run: Boolean) {
        val app = swiped ?: return; swiped = null
        if (run && BoardIconSwipe.fires(dy, speed, swipeWay, dp(BoardIconSwipe.WAY_DP), dp(420))) { haptic(); onIconSwipe(app, BoardIconSwipe.forSwipe(iconUp, iconDown, swipeWay), x, y) }
        postInvalidateOnAnimation()                       // the tile goes back to its place
    }
    private fun stepIconSwipe() {
        if (swiped != null || liftApp == null) return
        iconLift = if (reduceMotion) 0f else BoardDragRules.glide(iconLift, 0f, 1 / 60f)
        if (abs(iconLift) < 0.5f) { iconLift = 0f; liftApp = null } else postInvalidateOnAnimation()
    }
    private fun letDrawer(speed: Float) { if (pullsDrawer) { pullsDrawer = false; onDrawerLet(speed) } }
    var onAppLongPress: (BoardApp, Float, Float) -> Unit = { _, _, _ -> }
    var onOpenFolder: (FolderItem) -> Unit = {}
    var onLayoutChanged: () -> Unit = {}
    var onLayoutWillChange: () -> Unit = {}
    /** An app was dropped on this app. Returns the folder to add it to, or null to make a new folder. */
    var onDropOnApp: (BoardApp) -> FolderItem? = { null }
    /** An app carried out of a folder was dropped on the home; the Int is its place in items. */
    var onTakeOut: (FolderItem, BoardApp, Int) -> Unit = { _, _, _ -> }
    var onPin: (BoardApp) -> Unit = {}
    var onUnpin: (BoardApp) -> Unit = {}
    var onEmptyLongPress: () -> Unit = {}
    var onMarginReveal: () -> Unit = {}
    var showLabels = true
    var badgesEnabled = true

    // live settings, written by BoardSettings as set:* keys and read by applyPrefs()
    private var labelShadow = true
    private var labelColorOverride = 0      // 0 = use theme ink
    private var labelLines = 2
    private var labelFont: Typeface? = null    // null = the font of the theme
    private var jiggles = true                 // icons move a little in edit mode
    private var hapticsOn = true
    private var reduceMotion = false
    private var badgePlaces = BoardBadgePlaces.Places()
    private var badgeColorOverride = 0      // 0 = use theme rubric
    private var badgeScale = 1f
    private var badgePos = "tr"
    private var labelBg = "None"            // None | Pill | Box
    private var iconScale = 1f               // home icon size (0.5..1.5)
    private var labelScale = 1f               // home label size (Small/Medium/Large)
    private var dockScale = 1f                 // dock icon size (0.5..1.5)
    private var dimAlpha = 0                   // black layer over the wallpaper (0 = none)
    private var tidyItem: BoardItem? = null    // tile that is settling after a tidy or an undo
    private var tidyCollapse = true
    private var tidyStart = 0L
    private val tidySpring = BoardTidySpring()   // 1 = folder tile, 0 = app tile
    private var tidyApp: AppItem? = null
    private var tidyFolder: FolderItem? = null
    private var dockBgOn = true                // Show dock background (Settings, Dock)
    var widgetRules = BoardWidgetRules.Rules()
    private var homeLocked = false             // Lock desktop (Settings, Home screen)
    private var iconPackSaved = ""                // Icon pack (Settings, Icons)
    var onIconPack: (() -> Unit)? = null          // called when the chosen pack changes

    private var wallShown = ""
    private var wallMode = BoardWallpaperSource.Mode.BUILT_IN
    private var labelPlate = 0
    private var labelPlateInk = 0
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val plateRect = RectF()
    fun applyPrefs() {
        val p = context.getSharedPreferences("board", Context.MODE_PRIVATE)
        labelShadow = p.getBoolean("set:homeLabelShadow", true)
        labelColorOverride = runCatching { Color.parseColor(p.getString("set:homeLabelColor", "") ?: "") }.getOrDefault(0)
        labelLines = p.getInt("set:homeLabelLines", 2).coerceIn(1, 3)
        hapticsOn = p.getBoolean("set:haptics", true)
        reduceMotion = p.getBoolean("set:still", false)
        badgeColorOverride = runCatching { Color.parseColor(p.getString("set:badgeColor", "") ?: "") }.getOrDefault(0)
        badgeScale = (p.getInt("set:badgeSize", 100).coerceIn(50, 150)) / 100f
        badgePos = p.getString("set:badgePos", "tr") ?: "tr"
        labelBg = p.getString("set:homeLabelBg", "None") ?: "None"
        iconScale = (p.getInt("set:homeIconSize", 100).coerceIn(50, 150)) / 100f
        BoardLookFeel.load(p.all)                 // accent, font and text size of the whole launcher
        labelScale = when (p.getString("set:homeLabelSize", "Medium")) { "Small" -> 0.85f; "Large" -> 1.2f; else -> 1f }
        dockScale = (p.getInt("set:dockIconSize", 100).coerceIn(50, 150)) / 100f
        dimAlpha = BoardDim.alpha(p.getBoolean("set:wpDim", false), p.getInt("set:wpDimAmt", 20))
        dockBgOn = p.getBoolean("set:dockBgOn", true)
        homeLocked = p.getBoolean("set:lock", false)
        BoardArt.iconShape = BoardIconShape.parse(p.getString("set:icShape", null))
        BoardArt.iconLook = BoardIconLook.look(p.all)
        invalidate()
        iconUp = BoardIconSwipe.parse(p.getString(BoardIconSwipe.UP_KEY, null)); iconDown = BoardIconSwipe.parse(p.getString(BoardIconSwipe.DOWN_KEY, null))
        jiggles = p.getBoolean("set:jiggle", true)
        labelFont = BoardHomeIconStyle.family(BoardLookFeel.fontFor(p.getString("set:homeLabelFont", null), BoardLookFeel.now))?.let { Typeface.create(it, Typeface.NORMAL) }
        folderPreview = p.getString("set:fPreview", null); folderBack = BoardFolderStyle.shape(p.getString("set:fBg", null))
        folderAlpha = BoardFolderStyle.alpha(p.getInt("set:fBgAlpha", 0)); folderScale = p.getInt("set:fIconScale", BoardFolderStyle.FULL_SCALE)
        readDockLabels(p); dockSetup = BoardDockRules.setup(p.all); dockPage = BoardDockRules.clampPage(dockPage, dockSetup.pages); if (width == 0) dockOut = BoardDockRules.slide(dockSetup.shown)
        val across = BoardHomePadding.pad(p.getString("set:padW", null)); val down = BoardHomePadding.pad(p.getString("set:padH", null))
        if (across != padAcross || down != padDown) { if (width > 0) { spots.clear(); glideFromHere() }; padAcross = across; padDown = down }
        widgets?.look = BoardWidgetLook.look(p.all)
        readGrid(p)
        val pack = BoardIconPackChoice.saved(p.getString(BoardIconPackChoice.KEY, null))
        if (pack != iconPackSaved) { iconPackSaved = pack; onIconPack?.invoke() }
        badgePlaces = BoardBadgePlaces.places(p.all)
        wallMode = BoardWallpaperSource.fromPrefs(p.all)
        pageFx = BoardPageFx.fromPrefs(p.all)
        marks = BoardPageIndicator.look(p.all); marksPlaced = p.contains(BoardPageIndicator.POS_KEY)
        pageSpeed = BoardPageFx.level(p.all[BoardPageFx.SPEED_KEY])
        val ink = if (labelColorOverride != 0) labelColorOverride else (if (labelBg == "None") BoardKitArt.homeInk() else null) ?: this.ink
        labelPlate = BoardWallpaperSource.plate(ink, BoardTheme.paper, BoardTheme.ink, ::contrastRatio)
        labelPlateInk = BoardWallpaperSource.ink(ink, labelPlate, BoardTheme.paper, BoardTheme.ink, ::contrastRatio)
        platePaint.color = BoardWallpaperSource.plateFill(labelPlate)
        val kit = BoardStyleKits.forTheme(BoardThemes.active.name)
        val night = BoardTheme.night
        // the wallpaper is built again only when it changes: a slider calls this many times a second
        val wall = kit.id + night
        if (wall != wallShown) { wallShown = wall; BoardKitWallpaper.select(kit, night, false) }
        BoardKitWallpaper.prepare(width, height)
        widgetRules = BoardWidgetRules.rules(p.all)
        invalidate()
    }

    /** The style kit of the active theme. */
    fun currentKit(): BoardStyleKit = BoardStyleKits.forTheme(BoardThemes.active.name)
    /** True in night mode. */
    fun currentNight(): Boolean = BoardTheme.night

    /** A drag on a locked home changes nothing; a screen reader says why. */
    private fun refuseDrag() = announceForAccessibility("Home screen is locked")

    private fun haptic() { if (hapticsOn) performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }

    /** Plays the short settle motion on one tile. */
    fun startTidy(item: BoardItem, collapse: Boolean) {
        lastA11yKey = ""   // same number of tiles, but this one has a new description
        if (hapticsOn) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        if (reduceMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()) { tidyItem = null; invalidate(); return }
        tidyItem = item
        tidyCollapse = collapse
        tidyStart = android.os.SystemClock.uptimeMillis()
        postInvalidateOnAnimation()
    }

    /** Folder tile shrinking into its last app, or growing back over it (expand). Turns round in mid-flight. */
    fun playTidy(app: AppItem, folder: FolderItem, expand: Boolean) {
        lastA11yKey = ""   // same number of tiles, but this one has a new description
        if (hapticsOn) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        tidyItem = null
        if (reduceMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()) { tidyApp = null; tidyFolder = null; invalidate(); return }
        val to = if (expand) 1f else 0f
        val now = android.os.SystemClock.uptimeMillis()
        if (tidyFolder?.name == folder.name && tidySpring.running) tidySpring.retarget(to, now)
        else tidySpring.start(1f - to, to, now)
        tidyApp = app
        tidyFolder = folder
        postInvalidateOnAnimation()
    }

    /** True for the tile that is changing between a folder and its last app. */
    private fun isTidyTile(item: BoardItem): Boolean {
        val app = tidyApp ?: return false
        return item === tidyFolder || (item is AppItem && item.app.pkg == app.app.pkg)
    }

    /** Fills out, in px, with the last leaf: its left and right edge, and as bottom the top of the dock or of the system bar. */
    fun undoBarLeaf(out: RectF) {
        if (width == 0 || height == 0) { out.setEmpty(); return }
        val a = currentLayout()
        val left = dp(a.leafXs.last())
        out.set(left, 0f, left + dp(a.L), (height - dockGap()).toFloat())
    }

    // ---- undo toast: drawn here, stepped once per frame, placed per form factor (BoardUndoToast) ----
    /** A tap or an upward swipe on the toast asked for the last change to be taken back. */
    var onUndoToast: (() -> Unit)? = null
    private var toast: UndoToastAnimState? = null
    private var toastGeo: UndoToastGeometry? = null
    private val toastRect = RectF()
    private val toastAction = RectF()
    private val toastBounds = Rect()
    private var toastText = ""
    private var toastStepAt = 0L
    private var toastDown = false
    private var toastDragged = false
    private var toastDownY = 0f
    private var toastLastY = 0f
    private val toastShown get() = toast.let { it != null && it.phase != UndoToastPhase.HIDDEN }
    private val toastFocus get() = toastShown && toast?.focusReady == true
    private fun toastTextSize() = BoardFontScale.scaled(dp(15), resources.configuration.fontScale.coerceIn(1f, 2f))

    /** Shows the toast for this change; a toast that is already up is replaced. */
    fun showUndoToast(entry: BoardUndoEntry, nowMs: Long) {
        toast = createUndoToastState(entry.label, nowMs)
        toastStepAt = nowMs
        toastDown = false
        placeUndoToast()
        postInvalidateOnAnimation()
    }

    /** Hides the toast, with its short fade or at once. The home is not changed. */
    fun dismissUndoToast(animated: Boolean) {
        val s = toast ?: return
        toastDown = false
        toast = if (animated && !reduceMotion && s.phase != UndoToastPhase.HIDDEN)
            s.copy(phase = UndoToastPhase.DISMISSING, progress = 0f, dragOffsetPx = 0f, expiresAtMs = android.os.SystemClock.uptimeMillis(), focusReady = false)
        else null
        invalidate()
    }

    /** Works out where the toast sits. Called on a new size (rotate, fold, split screen) and when it is shown, never per frame. */
    private fun placeUndoToast() {
        if (width == 0 || height == 0) { toastGeo = null; return }
        val a = currentLayout()
        val rail = a.shelf == "rail"
        val twoLeaves = a.leafXs.size >= 2
        val form = if (rail) BoardFormFactor.TABLET else if (twoLeaves) BoardFormFactor.FOLDABLE else BoardFormFactor.PHONE
        // the seam is the gap between the last two leaves; with a side rail the bar ends above the system bar
        val hingeRight = if (twoLeaves) dp(a.leafXs.last()) else 0f
        val hingeLeft = if (twoLeaves) dp(a.leafXs[a.leafXs.size - 2] + a.L) else 0f
        val g = computeUndoToastGeometry(
            width, if (rail) height - dp(a.underRail).roundToInt() else height,
            (height - dockGap()).toFloat(), dp(a.left), hingeLeft, hingeRight,
            density, resources.configuration.fontScale, form
        )
        toastGeo = g
        toastRect.set(g.containerLeft, g.containerTop, g.containerRight, g.containerBottom)
        toastAction.set(g.actionLeft, g.actionTop, g.actionRight, g.actionBottom)
        toastAction.round(toastBounds)
        val size = txt.textSize
        txt.textSize = toastTextSize()
        toastText = ellipsize(toast?.label ?: "", (toastAction.left - toastRect.left - dp(24)).coerceAtLeast(0f))
        txt.textSize = size
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        BoardKitWallpaper.prepare(w, h)
        measureLeaves()
        if (toast != null) placeUndoToast()
    }

    /** The upward swipe or the tap was accepted: a light tick, then the owner of the layout takes the change back. */
    private fun commitUndoToast() {
        if (hapticsOn) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        if (reduceMotion) toast = null
        onUndoToast?.invoke()
    }

    /**
     * Touches on the toast. False, and nothing changed, while it is hidden or the touch starts outside it.
     * A tap on Undo or a swipe up of 96 dp takes the change back, a swipe down hides the toast.
     */
    fun handleUndoToastTouch(action: Int, x: Float, y: Float, nowMs: Long): Boolean {
        if (action == MotionEvent.ACTION_DOWN) {
            toastDown = toastShown && toastGeo != null && toastRect.contains(x, y)
            toastDragged = false; toastDownY = y; toastLastY = y
            return toastDown
        }
        if (!toastDown) return false
        val s = toast
        if (s == null || s.phase == UndoToastPhase.HIDDEN) {     // timed out under the finger: the rest of the touch is dropped
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) toastDown = false
            return true
        }
        when (action) {
            MotionEvent.ACTION_MOVE -> {
                if (toastDragged || abs(y - toastDownY) > slop) {
                    toastDragged = true
                    toast = onUndoToastDrag(s, y - toastLastY)
                    invalidate()
                }
                toastLastY = y
            }
            MotionEvent.ACTION_UP -> {
                toastDown = false
                if (toastDragged) {
                    if (s.dragOffsetPx >= dp(48)) dismissUndoToast(true)
                    else {
                        val (next, undo) = resolveUndoToastSwipeUp(s, dp(96), nowMs)
                        toast = next; toastStepAt = nowMs
                        if (undo) commitUndoToast()
                    }
                } else if (toastAction.contains(x, y)) {
                    val next = triggerUndoToastTap(s, nowMs)
                    toast = next
                    if (next.phase == UndoToastPhase.REVERTING && s.phase != UndoToastPhase.REVERTING) commitUndoToast()
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                toastDown = false
                if (s.phase == UndoToastPhase.DRAGGING) { toast = s.copy(phase = UndoToastPhase.VISIBLE, progress = 1f, focusReady = true); toastStepAt = nowMs }
                invalidate()
            }
        }
        return true
    }

    /** Steps and draws the toast. Runs only while one is up; allocates nothing. */
    private fun drawUndoToast(canvas: Canvas) {
        val before = toast ?: return
        val now = android.os.SystemClock.uptimeMillis()
        val s = stepUndoToastAnim(before, now, (now - toastStepAt).coerceAtLeast(0L))
        toastStepAt = now
        if (s.phase == UndoToastPhase.HIDDEN || toastGeo == null) { toast = null; return }
        toast = s
        val still = reduceMotion
        val alpha = when (s.phase) {
            UndoToastPhase.ENTERING -> if (still) 1f else s.progress
            UndoToastPhase.DISMISSING, UndoToastPhase.REVERTING -> if (still) 0f else 1f - s.progress
            else -> 1f
        }
        val a255 = (alpha * 255).roundToInt().coerceIn(0, 255)
        val rise = if (s.phase == UndoToastPhase.ENTERING && !still) (1f - s.progress) * dp(16) else 0f
        val r = toastRect
        canvas.save()
        canvas.translate(0f, s.dragOffsetPx + rise)
        // hard shadow, panel, black edge: the same build as the dock bar
        fill.shader = null; fill.color = line; fill.alpha = a255
        canvas.drawRect(r.left + 3 * px1, r.top + 3 * px1, r.right + 3 * px1, r.bottom + 3 * px1, fill)
        fill.color = BoardTheme.undoToastFill; fill.alpha = a255; canvas.drawRect(r, fill)
        stroke.color = line; stroke.alpha = a255; stroke.strokeWidth = 2 * px1
        canvas.drawRect(r.left + px1, r.top + px1, r.right - px1, r.bottom - px1, stroke)
        txt.color = BoardTheme.undoToastInk; txt.alpha = a255; txt.textSize = toastTextSize()
        val base = r.centerY() - (txt.descent() + txt.ascent()) / 2f
        txt.textAlign = Paint.Align.LEFT; canvas.drawText(toastText, r.left + dp(16), base, txt)
        // the Undo key: a divider and the word, in the same ink
        stroke.color = BoardTheme.undoToastInk; stroke.alpha = a255; stroke.strokeWidth = px1
        canvas.drawLine(toastAction.left, r.top + dp(8), toastAction.left, r.bottom - dp(8), stroke)
        txt.textAlign = Paint.Align.CENTER; canvas.drawText("Undo", toastAction.centerX(), base, txt)
        canvas.restore()
        fill.alpha = 255; stroke.alpha = 255; txt.alpha = 255
        when (s.phase) {
            UndoToastPhase.DRAGGING -> {}                                   // the finger drives the redraws
            UndoToastPhase.VISIBLE ->
                if (s.dragOffsetPx != 0f) postInvalidateOnAnimation()       // springing back
                else postInvalidateDelayed((s.expiresAtMs - now).coerceAtLeast(0L))
            else -> postInvalidateOnAnimation()
        }
    }

    // ---- an app picked up in the open folder window is carried over the home ----
    private var dragFolder: FolderItem? = null

    fun startFolderDrag(folder: FolderItem, app: BoardApp, x: Float, y: Float) {
        handler.removeCallbacks(pickup)
        pickedUp = true; dragItem = null; dragApp = app; dragFolder = folder; dragFromDock = false
        dragX = x; dragY = y; pressed = null; tidyItem = null
        startDragging()
        haptic()
        invalidate()
    }

    fun moveFolderDrag(x: Float, y: Float) {
        if (dragFolder == null) return
        if (!BoardLock.follows(homeLocked)) return
        dragTo(x, y)
    }

    /** Ends the carry. A drop on the dock or back on its own folder changes nothing. */
    fun endFolderDrag(x: Float, y: Float, dropped: Boolean) {
        val folder = dragFolder; val app = dragApp
        val onto = dropItem; val gl = gapLeaf; val ga = gapAt
        pickedUp = false; dragItem = null; dragApp = null; dragFolder = null
        stopDragging()
        invalidate()
        if (!dropped || folder == null || app == null) return
        if (!BoardLock.follows(homeLocked)) { refuseDrag(); return }
        if (railRect.contains(x, y)) return
        val hit = hits.firstOrNull { it.rect.contains(x, y) }
        if (hit != null && (hit.item == null || onto == null && hit.item === folder)) return
        val at = if (onto != null) items.indexOf(onto) else if (gl >= 0) leaves.take(gl).sumOf { it.size } + ga else endOfLeaf(x)
        onTakeOut(folder, app, at.coerceIn(0, items.size))
        dropEmptyPages()
    }

    private var gridRows = BoardGridSize.ROWS; private var gridCols = BoardGridSize.COLS      // Settings, Home screen, Desktop grid
    /** Tiles on one leaf. */
    val leafSize get() = BoardGridSize.capacity(gridRows, gridCols)
    /** Asks for the saved pages again, cut for the new number of rows and columns. */
    var onGridChanged: () -> Unit = {}
    // ---- widgets among the tiles (BoardFlow has the rules, BoardWidgetLayer the views) ----
    var widgets: BoardWidgetLayer? = null
    var onWidgetHold: (WidgetItem) -> Unit = {}
    var onShortcutTap: (ShortcutItem, RectF) -> Unit = { _, _ -> }
    var onShortcutHold: (ShortcutItem, Float, Float) -> Unit = { _, _, _ -> }
    /** Takes one tile off the home; Undo brings it back. */
    fun removeItem(token: String) { onLayoutWillChange(); glideFromHere(); showLeaves(leaves.map { l -> l.filterNot { tokenOf(it) == token } }); onLayoutChanged(); invalidate() }
    /** The finger on the home does something: it carries a tile, turns the page or pulls the drawer. */
    val hasFinger get() = pickedUp || moved
    private fun sizeOf(it: BoardItem?): BoardFlow.Size = if (it is WidgetItem) BoardFlow.trim(it.size, gridCols, gridRows) else BoardFlow.ONE
    private fun fitsLeaf(l: List<BoardItem>) = if (l.none { it is WidgetItem }) l.size <= leafSize else BoardFlow.fits(l.map { sizeOf(it) }, gridCols, gridRows)
    /** The places of the tiles of a leaf; with a gap, the place of the carried tile is among them. */
    private fun spotsOf(l: List<BoardItem>, gap: Int): List<BoardFlow.Spot> {
        val s = l.map { sizeOf(it) }.toMutableList(); if (gap in 0..s.size) s.add(gap, sizeOf(dragItem))
        return BoardFlow.place(s, gridCols, gridRows)
    }
    /** Tiles glide from where they are to the places of a new layout. */
    private fun glideFromHere() { hits.forEach { h -> h.item?.let { spots[tokenOf(it)] = floatArrayOf(h.rect.left, h.rect.top) } }; glideOn() }

    /** The size a widget has at first: as many cells as it asks for. */
    fun cellsFor(minW: Int, minH: Int): BoardFlow.Size {
        val a = currentLayout()
        return BoardFlow.Size(BoardFlow.cells(minW.toFloat(), dp(a.pitchX), dp(a.t), gridCols), BoardFlow.cells(minH.toFloat(), dp(a.pitch), dp(a.th + a.label), gridRows))
    }
    /** Puts a widget on the page shown, or on the next one with room for it, and goes there. */
    fun addWidget(item: BoardItem) {
        onLayoutWillChange()
        val l = leaves.map { it.toMutableList() }.toMutableList(); if (l.isEmpty()) l.add(ArrayList())
        var at = (page * leavesPerPage until l.size).firstOrNull { fitsLeaf(l[it] + item) } ?: -1
        if (at < 0) { while (l.size % leavesPerPage != 0) l.add(ArrayList()); at = l.size; l.add(ArrayList()) }
        l[at].add(item); showLeaves(l); onLayoutChanged()
        val to = at / leavesPerPage; if (to != page) startPage(to, if (to > page) 1 else -1) else invalidate()
    }
    fun removeWidget(item: WidgetItem) {
        onLayoutWillChange(); glideFromHere()
        showLeaves(leaves.map { l -> l.filterNot { it is WidgetItem && it.id == item.id } }); onLayoutChanged(); invalidate()
    }
    private var beforeResize: List<List<BoardItem>> = emptyList()
    /** A widget that is pulled freely: its id and the way of the finger from its corner. */
    var stretch: Triple<Int, Float, Float>? = null
        set(v) { field = v; invalidate() }
    fun startResize() { beforeResize = leaves }
    fun resize(item: WidgetItem, wanted: BoardFlow.Size): Boolean {
        val live = items.firstOrNull { it is WidgetItem && it.id == item.id } as? WidgetItem ?: return false
        val s = BoardFlow.trim(wanted, gridCols, gridRows)
        if (s == live.size) return false
        glideFromHere(); live.size = s; item.size = s
        showLeaves(beforeResize)                    // from the pages before, so what had to go to the next page comes back
        return true
    }
    /** The size that reaches a finger [x], [y] px from the corner of the widget. */
    fun sizeAt(x: Float, y: Float): BoardFlow.Size { val a = currentLayout(); return BoardFlow.Size(BoardFlow.pulled(x, dp(a.pitchX), dp(a.t), gridCols), BoardFlow.pulled(y, dp(a.pitch), dp(a.th + a.label), gridRows)) }
    fun widgetRect(item: WidgetItem, out: RectF): Boolean { val h = hits.firstOrNull { (it.item as? WidgetItem)?.id == item.id } ?: return false; out.set(h.rect); return true }

    private fun readGrid(p: android.content.SharedPreferences) {
        val r = BoardGridSize.rows(p.getInt("set:gridRows", BoardGridSize.ROWS)); val c = BoardGridSize.cols(p.getInt("set:gridCols", BoardGridSize.COLS))
        if (r == gridRows && c == gridCols) return
        spots.clear(); glideFromHere(); gridRows = r; gridCols = c; onGridChanged()
    }
    private var padAcross = BoardHomePadding.Pad.MEDIUM; private var padDown = BoardHomePadding.Pad.MEDIUM      // Settings, Home screen, Layout
    private fun currentLayout() = BoardHomePadding.fit(BoardGridSize.fit(BoardEngine.layout((width / density).roundToInt(), (height / density).roundToInt(), navDp), gridRows, gridCols), gridCols, gridRows, padAcross, padDown)

    /** Distance in px from the bottom edge up to the top of the dock (or of the system bar, with a side rail). */
    fun dockGap(): Int {
        if (width == 0 || height == 0) return 0
        val a = currentLayout()
        return if (a.shelf == "bottom") dp(a.underShelf + 8f + dockTile(a) + 20f).roundToInt() else dp(navDp).roundToInt()
    }

    /** Width in px that the side rail takes from the left (0 with a bottom dock). */
    fun railWidth(): Int = if (width == 0 || height == 0) 0 else dp(currentLayout().left).roundToInt()

    /** Opens the notification shade, or the quick settings. Uses the hidden StatusBarManager. */
    @SuppressLint("WrongConstant")
    fun expandShade(quickSettings: Boolean) {
        runCatching {
            val sb = context.getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod(if (quickSettings) "expandSettingsPanel" else "expandNotificationsPanel").invoke(sb)
        }
    }
    private val railRect = RectF()
    private var dragFromDock = false

    // ---- accessibility: expose every tile / dock pin / A-Z as a screen-reader node ----
    private val a11y = BoardA11y()
    init { ViewCompat.setAccessibilityDelegate(this, a11y); isFocusable = true }
    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        a11y.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)
    private var lastA11yKey = ""
    private fun syncA11y() {
        val key = "$page/${hits.size}/$toastFocus/$screens/${marks.style}/${marksHit.top}"
        if (key != lastA11yKey) { lastA11yKey = key; a11y.invalidateRoot() }
    }
    private fun a11yApp(h: Hit): BoardApp? = h.app ?: (h.item as? AppItem)?.app
    private fun a11yDesc(h: Hit): String = when {
        h.says != null -> h.says
        a11yApp(h) != null -> a11yApp(h)!!.label
        h.item is FolderItem -> (h.item as FolderItem).let { f -> "Folder ${f.name}, ${f.apps.size} ${if (f.apps.size == 1) "app" else "apps"}" }
        h.item is WidgetItem -> (h.item as WidgetItem).label + " widget"
        h.item is ShortcutItem -> (h.item as ShortcutItem).label + " shortcut"
        else -> "Open app drawer"
    }
    /** A window lies over the home: its tiles are no screen reader nodes until it closes. */
    var covered = false
        set(v) { if (field != v) { field = v; a11y.invalidateRoot() } }

    inner class BoardA11y : ExploreByTouchHelper(this) {
        override fun getVirtualViewAt(x: Float, y: Float): Int {
            if (covered) return INVALID_ID
            if (toastFocus && toastAction.contains(x, y)) return UNDO_NODE
            val i = hits.indexOfFirst { it.rect.contains(x, y) }
            return if (i >= 0) i else if (marksHit.contains(x, y)) PAGES_NODE else INVALID_ID
        }
        override fun getVisibleVirtualViews(ids: MutableList<Int>) {
            if (covered) return
            val top = marks.place == BoardPageIndicator.Place.TOP
            if (top && !marksHit.isEmpty) ids.add(PAGES_NODE)
            for (i in hits.indices) ids.add(i)
            if (!top && !marksHit.isEmpty) ids.add(PAGES_NODE)
            if (toastFocus) ids.add(UNDO_NODE)     // after every tile, dock item and key: their ids and order stay
        }
        override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
            if (id == UNDO_NODE) {
                node.contentDescription = "Undo"
                node.className = "android.widget.Button"
                node.isClickable = true; node.isFocusable = true
                if (toastFocus) node.setBoundsInParent(toastBounds) else node.setBoundsInParent(Rect(0, 0, 1, 1))
                node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
                return
            }
            if (id == PAGES_NODE) {
                node.contentDescription = BoardPageIndicator.spoken(page, screens); node.className = "android.widget.Button"
                node.isClickable = true; node.isFocusable = true; node.isScrollable = true
                val b = Rect(); marksHit.round(b); if (b.isEmpty) b.set(0, 0, 1, 1); node.setBoundsInParent(b)
                node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
                if (page < screens - 1) node.addAction(AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD)
                if (page > 0) node.addAction(AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD)
                return
            }
            val h = hits.getOrNull(id)
            if (h == null) { node.contentDescription = " "; node.setBoundsInParent(Rect(0, 0, 1, 1)); return }
            val appH = a11yApp(h)
            val hasNote = appH != null && BoardNotifications.has(appH.pkg)
            node.contentDescription = a11yDesc(h) + if (edit.isActive && h.item != null) (if (isPicked(h.item)) ", selected" else ", not selected") else "" + if (hasNote && badgesEnabled && BoardBadgePlaces.shows(badgePlaces, if (h.app != null || h.item is AppItem) BoardBadgePlaces.Where.HOME else BoardBadgePlaces.Where.DOCK, true)) { ", notification" } else ""
            node.className = "android.widget.Button"
            node.isClickable = true; node.isFocusable = true
            val r = Rect(); h.rect.round(r); node.setBoundsInParent(r)
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
            if (a11yApp(h) != null && !edit.isActive) {
                if (BoardIconSwipe.claims(iconUp)) node.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat(SWIPE_UP, iconUp.label))
                if (BoardIconSwipe.claims(iconDown)) node.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat(SWIPE_DOWN, iconDown.label))
            }
            if (a11yApp(h) != null || h.item is FolderItem || h.item is WidgetItem || h.item is ShortcutItem) node.addAction(AccessibilityNodeInfoCompat.ACTION_LONG_CLICK)
        }
        override fun onPerformActionForVirtualView(id: Int, action: Int, args: Bundle?): Boolean {
            if (id == UNDO_NODE) {
                val s = toast
                if (action != AccessibilityNodeInfoCompat.ACTION_CLICK || s == null || !toastFocus) return false
                toast = triggerUndoToastTap(s, android.os.SystemClock.uptimeMillis())
                commitUndoToast(); invalidate()
                return true
            }
            if (id == PAGES_NODE) {
                val to = when (action) { AccessibilityNodeInfoCompat.ACTION_CLICK -> (page + 1) % screens; AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD -> page + 1; AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD -> page - 1; else -> return false }
                if (to !in 0 until screens || to == page) return false
                startPage(to, if (to > page) 1 else -1); return true
            }
            val h = hits.getOrNull(id) ?: return false
            val app = a11yApp(h)
            if (edit.isActive) { h.item?.let { toggle(it) }; return h.item != null }
            return when (action) {
                SWIPE_UP, SWIPE_DOWN -> { app?.let { onIconSwipe(it, if (action == SWIPE_UP) iconUp else iconDown, h.rect.centerX(), h.rect.centerY()) }; app != null }
                AccessibilityNodeInfoCompat.ACTION_CLICK -> when {
                    app != null -> { app.launch(null); true }
                    h.item is FolderItem -> { onOpenFolder(h.item as FolderItem); true }
                    h.item is WidgetItem -> false
                    h.item is ShortcutItem -> { onShortcutTap(h.item as ShortcutItem, h.rect); true }
                    else -> { h.action(); true }
                }
                AccessibilityNodeInfoCompat.ACTION_LONG_CLICK -> when {
                    app != null -> { onAppLongPress(app, h.rect.centerX(), h.rect.centerY()); true }
                    h.item is FolderItem -> { onOpenFolder(h.item as FolderItem); true }
                    h.item is WidgetItem -> { onWidgetHold(h.item as WidgetItem); true }
                    h.item is ShortcutItem -> { onShortcutHold(h.item as ShortcutItem, h.rect.centerX(), h.rect.centerY()); true }
                    else -> false
                }
                else -> false
            }
        }
    }

    private companion object {
        /** Screen-reader id of the Undo key on the toast: above every tile, dock and key id. */
        const val UNDO_NODE = 1_000_000
        const val PAGES_NODE = 1_000_001
        const val SWIPE_UP = 0x01000001; const val SWIPE_DOWN = 0x01000002
    }

    private var leaves: List<List<BoardItem>> = emptyList()
    private var page = 0
    /** The page Home returns to (BoardPageManager keeps it; clamped to the pages that exist). */
    var defaultPage = 0
    /** How many leaves one page shows: one on a small screen, two on a wide one. (It was always 2: a phone never showed every second leaf.) */
    var leavesPerPage = 1
        private set
    private val screens get() = maxOf(1, (leaves.size + leavesPerPage - 1) / leavesPerPage)
    private fun measureLeaves() {
        if (width == 0 || height == 0) return
        val n = currentLayout().leafXs.size.coerceAtLeast(1)
        if (n != leavesPerPage) { page = page * leavesPerPage / n; leavesPerPage = n; page = page.coerceIn(0, screens - 1); pageOff = 0f; settling = false }
    }
    /** The leaf under [x] on the page shown. */
    private fun leafAt(x: Float): Int {
        val xs = currentLayout().leafXs
        return page * leavesPerPage + xs.indexOfLast { dp(it) <= x }.coerceAtLeast(0)
    }
    /** Where a tile dropped on free space at [x] goes in the flat list: after the last tile of that leaf. */
    private fun endOfLeaf(x: Float): Int = leaves.take(leafAt(x) + 1).sumOf { it.size }

    /** How many pages the home has now. */
    val pageCount: Int get() = screens

    /** Jumps to the default page without the page-turn animation. */
    fun goToDefaultPage() {
        val to = defaultPage.coerceIn(0, screens - 1)
        if (to != page) { page = to; invalidate() }
    }

    private data class Hit(val rect: RectF, val item: BoardItem?, val app: BoardApp?, val action: () -> Unit, val says: String? = null)
    private val hits = ArrayList<Hit>()
    private var pressed: RectF? = null

    // page-turn spring
    private var pageOff = 0f                      // how far the page is from its place now
    private var pageFrom = 0f; private var pageVelocity = 0f; private var settleStart = 0L; private var settling = false
    private var sideways = false                   // the finger moves the page
    private var wentLeft = false                   // this swipe has gone to the left at some point
    private var grabbedAt = 0f                     // where the page was when it was caught
    private var speedo: android.view.VelocityTracker? = null

    // how pages turn: Settings, Home screen, Pages
    private var pageFx = BoardPageFx.Effect.STANDARD
    private var pageSpeed = BoardPageFx.DEFAULT_LEVEL
    private val pagePose = BoardPageFx.Pose()

    /** Lets the page go from where it is: it settles in its place with a spring that starts at the finger's speed. */
    private fun release(speed: Float) {
        if (reduceMotion || pageOff == 0f && speed == 0f) { pageOff = 0f; settling = false; invalidate(); return }
        pageFrom = pageOff; pageVelocity = speed; settleStart = System.nanoTime(); settling = true; postInvalidateOnAnimation()
    }
    private fun pageWay() = width - dp(currentLayout().left)
    private fun stepSettle() {
        if (!settling) return
        val t = (System.nanoTime() - settleStart) / 1e9f
        pageOff = BoardPageFx.spring(pageFrom, pageVelocity, t, pageSpeed)
        if (t > 0.9f || t > 0.12f && abs(pageOff) < 0.6f) { pageOff = 0f; settling = false }
    }

    // ---- touch / drag state ----
    private var downX = 0f; private var downY = 0f
    // ---- edit mode: tap selects, a drag takes the whole selection along, a swipe still turns the page ----
    val edit = BoardEditMode.State()
    var onEditChanged: () -> Unit = {}
    fun tokenOf(it: BoardItem): String = when (it) { is AppItem -> "a:" + it.app.pkg; is FolderItem -> "f:" + it.name; is WidgetItem -> BoardFlow.token(it.id); is ShortcutItem -> it.token }
    private fun isPicked(it: BoardItem) = edit.isActive && tokenOf(it) in edit.selected
    private fun toggle(item: BoardItem) { if (item is WidgetItem) return; edit.select(tokenOf(item)); haptic(); lastA11yKey = ""; invalidate(); onEditChanged() }

    /** Takes the selection to the page shown (its first leaf with room, else the last one). */
    fun moveSelectionHere() {
        val first = page * leavesPerPage; val n = edit.selected.size
        val li = (first until first + leavesPerPage).firstOrNull { (leaves.getOrNull(it)?.filter { t -> !isPicked(t) }?.sumOf { t -> sizeOf(t).let { s -> s.w * s.h } } ?: 0) + n <= leafSize } ?: (first + leavesPerPage - 1)
        moveSelection(li, null)
    }
    private fun moveSelection(leaf: Int, before: BoardItem?) {
        onLayoutWillChange()
        showLeaves(BoardEditMode.moveGroup(leaves, leaf, before, { fitsLeaf(it) }) { isPicked(it) })
        onLayoutChanged()
    }

    /** Puts the selected apps in one new folder, where the first of them was. */
    fun folderSelection() {
        if (!BoardEditMode.canFolder(edit.selected)) return
        val apps = items.filter { isPicked(it) }.mapNotNull { (it as? AppItem)?.app }
        val first = items.firstOrNull { isPicked(it) } ?: return
        onLayoutWillChange()
        val made = FolderItem("Folder", apps.toMutableList())
        showLeaves(leaves.map { l -> l.mapNotNull { if (it === first) made else if (isPicked(it)) null else it } })
        edit.clearSelection()
        onLayoutChanged()
    }

    private fun drawPickMark(canvas: Canvas, item: BoardItem, x: Float, y: Float, w: Float, h: Float) {
        val on = isPicked(item); val s = dp(18); val l = x + w - s + dp(4); val t = y - dp(4)
        if (on) { stroke.color = BoardTheme.rubric; stroke.strokeWidth = dp(3); canvas.drawRect(x - dp(1), y - dp(1), x + w + dp(1), y + h + dp(1), stroke) }
        fill.shader = null; fill.color = if (on) BoardTheme.rubric else paper; canvas.drawRect(l, t, l + s, t + s, fill)
        stroke.color = line; stroke.strokeWidth = dp(1.5f); canvas.drawRect(l, t, l + s, t + s, stroke)
        if (on) { stroke.color = paper; stroke.strokeWidth = dp(2.5f); canvas.drawLine(l + s * .22f, t + s * .52f, l + s * .43f, t + s * .74f, stroke); canvas.drawLine(l + s * .43f, t + s * .74f, l + s * .8f, t + s * .27f, stroke) }
    }

    // ---- dragging: the others make room, the edge turns the page, the tile glides into its place ----
    private var gapLeaf = -1; private var gapAt = -1                      // where the tile would land now
    private var wantLeaf = -1; private var wantAt = -1                    // where the finger rests; becomes the gap after a moment
    private var dropItem: BoardItem? = null                              // the tile under the middle of the finger: a folder is made
    private val spots = HashMap<String, FloatArray>()                    // where every tile is drawn now, while they move
    private var gliding = false; private var glideAt = 0L; private var glideDt = 0f; private var stillMoving = false
    private val openGap = Runnable { if (pickedUp && (gapLeaf != wantLeaf || gapAt != wantAt)) { gapLeaf = wantLeaf; gapAt = wantAt; tick(); glideOn() } }
    private var edgeDir = 0
    private var far = 0.0                                                // the furthest the finger has been from where it lifted the tile
    private var ownLeaf = -1; private var ownAt = -1                      // the place it was lifted from
    private var pagesBefore = -1                                         // leaves before this drag made a new page (-1: it made none)
    private val edgeTurn: Runnable = object : Runnable {
        override fun run() {
            if (!pickedUp || edgeDir == 0) return
            val last = leaves.drop(page * leavesPerPage).take(leavesPerPage)
            // past the last page a new one is made, as long as this one is not empty itself
            if (edgeDir > 0 && page == screens - 1 && last.any { l -> l.any { !lifted(it) } }) {
                val full = leaves + List((leavesPerPage - leaves.size % leavesPerPage) % leavesPerPage + leavesPerPage) { emptyList<BoardItem>() }
                if (pagesBefore < 0) pagesBefore = leaves.size
                showLeaves(full)
            }
            val to = page + edgeDir
            if (to in 0 until screens) {
                // back on the page it came from, its own place is free again
                val own = ownLeaf >= 0 && ownLeaf / leavesPerPage == to
                gapLeaf = if (own) ownLeaf else -1; gapAt = if (own) ownAt else -1; wantLeaf = gapLeaf; wantAt = gapAt
                dropItem = null; haptic(); startPage(to, edgeDir); dragTo(dragX, dragY); handler.postDelayed(this, BoardDragRules.EDGE_MS * 2) }
        }
    }
    private fun tick() { if (hapticsOn) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
    /** The tiles that are under the finger and so not in the grid. */
    private fun lifted(it: BoardItem) = pickedUp && (it === dragItem || isPicked(it) && dragItem?.let { d -> isPicked(d) } == true)
    private fun glideOn() { if (reduceMotion) { invalidate(); return }; if (!gliding) { gliding = true; glideAt = System.nanoTime() }; postInvalidateOnAnimation() }

    /** Where a tile is drawn while tiles move: a little closer to its place with every frame. */
    private fun spot(item: BoardItem, tx: Float, ty: Float): FloatArray? {
        if (!gliding) return null
        val p = spots.getOrPut(tokenOf(item)) { floatArrayOf(tx, ty) }
        p[0] = BoardDragRules.glide(p[0], tx, glideDt); p[1] = BoardDragRules.glide(p[1], ty, glideDt)
        if (abs(p[0] - tx) > 0.6f || abs(p[1] - ty) > 0.6f) stillMoving = true else { p[0] = tx; p[1] = ty }
        return p
    }

    /** The finger with the tile is at this place now. */
    private fun dragTo(x: Float, y: Float) {
        dragX = x; dragY = y
        val a = currentLayout(); val overDock = railRect.contains(x, y)
        val dir = if (overDock) 0 else if (x < dp(a.left) + dp(26)) -1 else if (x > width - dp(26)) 1 else 0
        if (dir != edgeDir) { edgeDir = dir; handler.removeCallbacks(edgeTurn); if (dir != 0) handler.postDelayed(edgeTurn, BoardDragRules.EDGE_MS) }
        val before = dropItem; dropItem = null
        if (!overDock && dir == 0 && pageOff == 0f) {
            val li = leafAt(x); val left = dp(a.leafXs.getOrElse(li - page * leavesPerPage) { a.leafXs.last() } + a.m); val top = dp(a.top)
            val list = leaves.getOrNull(li).orEmpty().filter { !lifted(it) }
            val own = sizeOf(dragItem); val gap = if (li == gapLeaf) gapAt else -1          // a widget lands with its first cell where that is now
            val aim = BoardDragRules.aim(x - left - (own.w - 1) * dp(a.pitchX) / 2, y - top - (own.h - 1) * dp(a.pitch) / 2, dp(a.pitchX), dp(a.pitch), dp(a.t), dp(a.th),
                spotsOf(list, gap), gap, gridCols) { n -> dragItem !is WidgetItem && dragItem !is ShortcutItem && list.getOrNull(n).let { it is AppItem || it is FolderItem } }
            val onto = list.getOrNull(aim.onto)
            if (onto != null && onto !== dragFolder) { dropItem = onto; handler.removeCallbacks(openGap); wantLeaf = gapLeaf; wantAt = gapAt }
            else if (aim.insert >= 0) {
                val to = if (own.single) aim.insert else BoardFlow.seat(list.map { sizeOf(it) }, aim.insert, own, gridCols, gridRows)
                if (li == wantLeaf && to == wantAt) { invalidate(); return }
                wantLeaf = li; wantAt = to
                handler.removeCallbacks(openGap); handler.postDelayed(openGap, BoardDragRules.WAIT_MS)
            }
        } else handler.removeCallbacks(openGap)
        if (dropItem != null && dropItem !== before) tick()
        invalidate()
    }

    /** A tile was lifted: its own place stays free until the finger goes somewhere else. */
    private fun startDragging() {
        spots.clear(); edgeDir = 0; dropItem = null; pagesBefore = -1
        val li = leaves.indexOfFirst { l -> l.any { it === dragItem } }
        gapLeaf = li; gapAt = if (li >= 0) leaves[li].takeWhile { it !== dragItem }.count { !lifted(it) } else -1
        wantLeaf = gapLeaf; wantAt = gapAt; ownLeaf = gapLeaf; ownAt = gapAt
        glideOn()
    }
    private fun stopDragging() { handler.removeCallbacks(openGap); handler.removeCallbacks(edgeTurn); edgeDir = 0; gapLeaf = -1; gapAt = -1; wantLeaf = -1; wantAt = -1; dropItem = null; glideOn() }

    /** A page made during the drag goes again when nothing was put on it. */
    private fun dropEmptyPages() {
        val n = pagesBefore; pagesBefore = -1
        if (n < 0 || leaves.size <= n) return
        var keep = leaves.size
        while (keep > n && leaves[keep - 1].isEmpty()) keep--
        if (keep == leaves.size) return
        val was = page; showLeaves(leaves.take(keep)); page = page.coerceIn(0, screens - 1)
        if (page != was) { pageOff += (page - was) * pageWay(); release(0f) }
        onLayoutChanged()
    }

    /** Lets the tile glide from the finger into its place. */
    private fun landFrom(item: BoardItem, x: Float, y: Float) { val a = currentLayout(); val s = sizeOf(item); spots[tokenOf(item)] = floatArrayOf(x - widthOf(a, s) / 2, y - heightOf(a, s) / 2) }
    private fun widthOf(a: BoardEngine.Layout, s: BoardFlow.Size) = dp(a.t + (s.w - 1) * a.pitchX)
    private fun heightOf(a: BoardEngine.Layout, s: BoardFlow.Size) = dp(a.th + (s.h - 1) * a.pitch + if (s.single) 0 else a.label)

    private var downHit: Hit? = null
    private var moved = false
    private var pickedUp = false
    private var dragItem: BoardItem? = null
    private var dragApp: BoardApp? = null
    private var dragX = 0f; private var dragY = 0f
    private val handler = Handler(Looper.getMainLooper())
    private val pickup = Runnable {
        val h = downHit
        if (moved) return@Runnable
        if (h != null && (h.item != null || h.app != null)) {
            if (edit.isActive && h.item == null) return@Runnable                 // the dock rests while tiles are selected
            pickedUp = true; dragItem = h.item; dragApp = h.app; tidyItem = null
            dragX = downX; dragY = downY   // a locked tile gets no move, so it is lifted where it was held
            dragFromDock = (h.item == null && h.app != null) // picked up from the rail/dock
            if (!dragFromDock) startDragging()
            haptic()
            pressed = null; invalidate()
        } else if (h == null && !edit.isActive) {
            haptic(); scrubs = false
            onEmptyLongPress()
        }
    }

    private var lastTapAt = 0L; private var lastTapX = 0f; private var lastTapY = 0f
    private var twoDown = false; private var twoSpan = 0f; private var twoY = 0f

    /** Two-finger gestures: from the second finger down until all fingers are up, nothing else reacts. */
    private fun twoFingers(e: MotionEvent): Boolean {
        fun span() = hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> twoDown = false
            MotionEvent.ACTION_POINTER_DOWN -> if (e.pointerCount == 2 && !pickedUp && !pullsDrawer && !edit.isActive) {
                handler.removeCallbacks(pickup); twoDown = true; pressed = null; moved = false; if (sideways) { sideways = false; release(0f) }
                twoSpan = span(); twoY = (e.getY(0) + e.getY(1)) / 2; invalidate()
            }
            MotionEvent.ACTION_POINTER_UP -> if (twoDown && e.pointerCount == 2)
                BoardGestureActions.twoFinger(twoSpan, span(), (e.getY(0) + e.getY(1)) / 2 - twoY, dp(70))?.let { onGesture(it) }
        }
        val mine = twoDown
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) twoDown = false
        return mine
    }

    /** Turns one page forward or back when there is one. */
    fun turnPage(by: Int) { val to = page + by; if (to in 0 until screens) startPage(to, by) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (handleUndoToastTouch(e.actionMasked, e.x, e.y, android.os.SystemClock.uptimeMillis())) return true
        if (twoFingers(e)) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; moved = false; pickedUp = false; sideways = false; wentLeft = false; far = 0.0; letDrawer(0f); swipesDock = false
                speedo?.recycle(); speedo = android.view.VelocityTracker.obtain().also { it.addMovement(e) }
                if (settling && abs(pageOff) > slop) {          // a moving page is caught where it is
                    settling = false; sideways = true; moved = true; grabbedAt = pageOff; downHit = null; pressed = null; invalidate()
                    return true
                }
                grabbedAt = 0f
                downHit = hits.firstOrNull { it.rect.contains(e.x, e.y) }
                pressed = downHit?.takeIf { it.app != null || it.item != null }?.rect
                if (pressed != null) invalidate()
                handler.postDelayed(pickup, 420)
                scrubs = downHit == null && !edit.isActive && marksHit.contains(e.x, e.y)
            }
            MotionEvent.ACTION_MOVE -> {
                if (scrubs && !moved && hypot((e.x - downX).toDouble(), (e.y - downY).toDouble()) > slop) {
                    if (abs(e.x - downX) > abs(e.y - downY)) { moved = true; handler.removeCallbacks(pickup) } else scrubs = false          // up and down stay what they are
                }
                if (scrubs) { if (moved) scrubTo(e.x); return true }
                if (pickedUp) {
                    far = maxOf(far, hypot((e.x - downX).toDouble(), (e.y - downY).toDouble()))
                    if (BoardLock.follows(homeLocked)) {
                        if (dragFromDock) { dragX = e.x; dragY = e.y; invalidate() } else dragTo(e.x, e.y)
                    }
                } else {
                    speedo?.addMovement(e)
                    if (!moved && hypot((e.x - downX).toDouble(), (e.y - downY).toDouble()) > slop) {
                        moved = true; handler.removeCallbacks(pickup); pressed = null; settling = false
                        if (startIconSwipe(e.x - downX, e.y - downY)) downY = e.y
                        val rail = currentLayout().shelf == "rail"
                        if (swiped == null && dockSetup.pages > 1 && dockArea.contains(downX, downY) && dockOut == 0f && (abs(e.x - downX) > abs(e.y - downY)) != rail) {
                            swipesDock = true; dockSettles = false; dockFrom = dockOff; if (rail) downY = e.y else downX = e.x
                        }
                        sideways = swiped == null && !swipesDock && abs(e.x - downX) > abs(e.y - downY); if (sideways) downX = e.x      // no jump when the movement starts
                        if (swiped == null && !swipesDock && !sideways && e.y < downY && !edit.isActive && onDrawerStart()) { pullsDrawer = true; downY = e.y }
                        invalidate()
                    }
                    if (swiped != null) { iconLift = if (reduceMotion) 0f else BoardIconSwipe.lift(e.y - downY, dp(BoardIconSwipe.LIFT_DP)); invalidate() }
                    if (swipesDock) {
                        val way = dockFrom + if (currentLayout().shelf == "rail") e.y - downY else e.x - downX
                        dockOff = BoardPaging.offset(way, dockWay(), !dockSetup.infinite && dockPage == 0, !dockSetup.infinite && dockPage == dockSetup.pages - 1); invalidate()
                    }
                    if (pullsDrawer) onDrawerPull(downY - e.y)
                    if (sideways) { pageOff = BoardPaging.offset(grabbedAt + e.x - downX, pageWay(), page == 0, page == screens - 1); if (pageOff < -slop) wentLeft = true; invalidate() }
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(pickup)
                if (scrubs) { scrubTo(e.x); scrubs = false; moved = false; if (reduceMotion) thumb = -1f; return true }
                if (pickedUp) {
                    when (BoardLock.onRelease(homeLocked, maxOf(far, hypot((e.x - downX).toDouble(), (e.y - downY).toDouble())), slop.toDouble())) {
                        // held in place -> context menu (apps) or open (folder)
                        BoardLock.Release.MENU -> if (edit.isActive) dragItem?.let { toggle(it) } else dragApp?.let { onAppLongPress(it, e.x, e.y) }
                            ?: (dragItem as? FolderItem)?.let { onOpenFolder(it) } ?: (dragItem as? WidgetItem)?.let { onWidgetHold(it) } ?: (dragItem as? ShortcutItem)?.let { onShortcutHold(it, e.x, e.y) }
                        BoardLock.Release.DROP -> drop(e.x, e.y)
                        BoardLock.Release.NOTHING -> refuseDrag()
                    }
                } else if (moved) {
                    val dx = e.x - downX; val dy = e.y - downY
                    if (sideways) { /* the page settles below */ }
                    else if (swipesDock) {
                        speedo?.addMovement(e); speedo?.computeCurrentVelocity(1000, dp(6000)); val v = (if (currentLayout().shelf == "rail") speedo?.yVelocity else speedo?.xVelocity) ?: 0f
                        val by = BoardPaging.settle(dockOff, v, dockWay(), !dockSetup.infinite && dockPage == 0, !dockSetup.infinite && dockPage == dockSetup.pages - 1, dp(420))
                        if (by != 0) { dockPage = BoardDockRules.turn(dockPage, by, dockSetup.pages, dockSetup.infinite); dockOff += by * dockWay(); lastA11yKey = ""; if (hapticsOn) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
                        releaseDock(if (by == 0) 0f else v)
                    }
                    else if (swiped != null) { speedo?.addMovement(e); speedo?.computeCurrentVelocity(1000, dp(6000)); endIconSwipe(dy, speedo?.yVelocity ?: 0f, e.x, e.y, true) }
                    else if (pullsDrawer) { speedo?.addMovement(e); speedo?.computeCurrentVelocity(1000, dp(6000)); letDrawer(-(speedo?.yVelocity ?: 0f)) }
                    else if (edit.isActive && abs(dy) > abs(dx)) { /* no drawer and no shade while tiles are selected */ }
                    else if (abs(dy) > abs(dx) && abs(dy) > dp(70)) {
                        onGesture(if (dy > 0) BoardGestureActions.Gesture.SWIPE_DOWN else BoardGestureActions.Gesture.SWIPE_UP)
                    }
                    if (sideways) {
                        speedo?.addMovement(e); speedo?.computeCurrentVelocity(1000, dp(6000)); val v = speedo?.xVelocity ?: 0f
                        val by = BoardPaging.settle(pageOff, v, pageWay(), page == 0, page == screens - 1, dp(420))
                        if (by == 0 && page == 0 && dx > dp(60) && v >= 0 && !wentLeft && !edit.isActive) onMarginReveal()          // to the right on the first page: widgets
                        page += by; pageOff += by * pageWay()
                        release(if (by == 0 && page in setOf(0, screens - 1)) 0f else v)
                    }
                } else {
                    val h = hits.firstOrNull { it.rect.contains(e.x, e.y) }
                    val app = h?.app; val item = h?.item
                    if (edit.isActive) { item?.let { toggle(it) } }
                    else if (app != null) {
                        val r = h.rect
                        val opts = if (reduceMotion) null else android.app.ActivityOptions.makeScaleUpAnimation(this, r.left.toInt(), r.top.toInt(), r.width().toInt(), r.height().toInt())
                        app.launch(opts)
                    } else if (item is FolderItem) onOpenFolder(item)
                    else if (item is ShortcutItem) onShortcutTap(item, h.rect)
                    else if (h != null) h.action()
                    else {
                        val now = e.eventTime
                        if (BoardGestureActions.isDoubleTap(lastTapAt, now, hypot(e.x - lastTapX, e.y - lastTapY), dp(48))) { lastTapAt = 0; onGesture(BoardGestureActions.Gesture.DOUBLE_TAP) }
                        else { lastTapAt = now; lastTapX = e.x; lastTapY = e.y }
                    }
                }
                if (pickedUp) { pickedUp = false; stopDragging(); dropEmptyPages() }; dragItem = null; dragApp = null; pressed = null; moved = false; dragFromDock = false
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { scrubs = false; thumb = -1f; if (swipesDock) { swipesDock = false; releaseDock(0f) }; endIconSwipe(0f, 0f, 0f, 0f, false); letDrawer(-dp(6000)); if (sideways) { sideways = false; release(0f) }; handler.removeCallbacks(pickup); if (pickedUp) { pickedUp = false; stopDragging(); dropEmptyPages() }; dragItem = null; pressed = null; moved = false; invalidate() }
        }
        return true
    }

    private fun drop(x: Float, y: Float) {
        val app = dragApp
        // dock (rail) interactions: drag in to pin, drag out to unpin
        if (dragFromDock) {
            if (app != null && !railRect.contains(x, y)) onUnpin(app)
            return
        }
        if (app != null && railRect.contains(x, y)) { onPin(app); return } // home app -> dock (stays on home)

        val dragged = dragItem ?: return
        if (edit.isActive) {
            if (!isPicked(dragged)) edit.select(tokenOf(dragged))
            val free = leaves.getOrNull(gapLeaf).orEmpty().filter { !isPicked(it) }
            val over = dropItem ?: free.getOrNull(gapAt)
            val to = if (dropItem != null) leaves.indexOfFirst { l -> l.any { it === dropItem } } else if (gapLeaf >= 0) gapLeaf else leafAt(x)
            landFrom(dragged, x, y); items.filter { isPicked(it) }.forEach { landFrom(it, x, y) }
            moveSelection(to, over)
            return
        }
        onLayoutWillChange()
        val target = dropItem; val gl = gapLeaf; val ga = gapAt
        if (target is AppItem && dragged is AppItem) {
            val folder = onDropOnApp(target.app)
            if (folder != null) {
                // the home was reloaded, so the dragged tile is found again by its package
                val tile = items.firstOrNull { it is AppItem && it.app.pkg == dragged.app.pkg }
                if (tile != null && folder.apps.size < 12) { folder.apps.add(dragged.app); items = items.filter { it !== tile } }
                onLayoutChanged()
                return
            }
        }
        val lists = leaves.map { it.toMutableList() }.toMutableList()
        lists.forEach { l -> l.removeAll { it === dragged } }
        val home = lists.firstOrNull { l -> l.any { it === target } }
        when {
            target is AppItem && dragged is AppItem -> {
                val folder = FolderItem("Folder", mutableListOf(target.app, dragged.app))
                if (home != null) home[home.indexOf(target)] = folder
            }
            target is FolderItem && dragged is AppItem && target.apps.size < 12 -> {
                target.apps.add(dragged.app)
            }
            else -> {
                // reorder: insert near the target, else append on this page
                landFrom(dragged, x, y)
                if (home != null && target != null) home.add(home.indexOf(target), dragged)
                else if (gl >= 0) { while (lists.size <= gl) lists.add(ArrayList()); lists[gl].add(ga.coerceIn(0, lists[gl].size), dragged) }
                else { val li = leafAt(x); while (lists.size <= li) lists.add(ArrayList()); lists[li].add(dragged) }
            }
        }
        showLeaves(lists)
        onLayoutChanged()
    }

    private fun startPage(to: Int, dir: Int) {
        page = to; pageOff += dir * pageWay(); release(0f)
    }

    // tick the live Clock face once a second while one is on screen
    private val tick = object : Runnable {
        override fun run() { if (clockOnScreen()) invalidate(); postDelayed(this, 1000) }
    }
    private fun clockOnScreen(): Boolean {
        val onPage = (page * leavesPerPage until (page + 1) * leavesPerPage).any { li ->
            li < leaves.size && leaves[li].any { it is AppItem && BoardArt.isLive(BoardArt.knownGlyph(it.app.label) ?: "") }
        }
        return onPage || pins.any { BoardArt.isLive(BoardArt.knownGlyph(it.label) ?: "") }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); postDelayed(tick, 1000) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        hits.clear()
        if (!BoardWallpaperSource.showsSystem(wallMode)) canvas.drawBitmap(BoardWallpaper.bitmap(width, height), 0f, 0f, wallPaint)
        if (dimAlpha > 0) { fill.shader = null; fill.color = Color.argb(dimAlpha, 0, 0, 0); canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill) }
        val a = currentLayout()
        if (a.leafXs.size.coerceAtLeast(1) != leavesPerPage) measureLeaves()

        val contentW = width - dp(a.left)
        if (tidySpring.running && tidySpring.step(android.os.SystemClock.uptimeMillis())) postInvalidateOnAnimation()
        stepSettle(); stepIconSwipe()
        if (gliding) { val t = System.nanoTime(); glideDt = ((t - glideAt) / 1e9f).coerceIn(0f, 0.05f); glideAt = t; stillMoving = false }
        val off = pageOff
        val other = if (off > 0f && page > 0) page - 1 else if (off < 0f && page < screens - 1) page + 1 else -1
        if (other < 0) drawScreen(canvas, a, page, off, off == 0f)
        else {
            // a widget is a view of its own and only slides: with one on either page both pages slide
            val fx = if (hasWidget(page) || hasWidget(other)) BoardPageFx.Effect.STANDARD else pageFx
            val off2 = if (other < page) off - contentW else off + contentW
            // the page that lies below is drawn first: in a stack the right one, else the one farther away
            val otherFirst = if (fx == BoardPageFx.Effect.STACK) other > page else abs(off2) > abs(off)
            if (otherFirst) drawTurning(canvas, a, other, off2, contentW, fx)
            drawTurning(canvas, a, page, off, contentW, fx)
            if (!otherFirst) drawTurning(canvas, a, other, off2, contentW, fx)
        }

        stepDock()
        if (dockLabelSpring.running && dockLabelSpring.step(android.os.SystemClock.uptimeMillis())) postInvalidateOnAnimation()
        if (!edit.isActive && dockOut < 1f) {                                        // the edit bar takes the place of the dock
            val before = hits.size
            if (dockOut > 0f) { canvas.save(); if (a.shelf == "rail") canvas.translate(-dockOut * dp(112), 0f) else canvas.translate(0f, dockOut * dockGap()) }
            drawRail(canvas, a); drawBottomDock(canvas, a)
            if (dockOut > 0f) { canvas.restore(); while (hits.size > before) hits.removeAt(hits.size - 1) }
        }
        if (dockOut > 0f) { railRect.setEmpty(); hits.removeAll { it.says != null } }
        drawMarks(canvas, a)
        if (toast != null) drawUndoToast(canvas)
        if (pickedUp) drawDragging(canvas, a)
        if (gliding) { if (stillMoving || pickedUp) postInvalidateOnAnimation() else { gliding = false; spots.clear() } }
        widgets?.done()
        if (edit.isActive && jiggles && !reduceMotion && !homeLocked) postInvalidateOnAnimation()
        if (settling) postInvalidateOnAnimation()
        syncA11y()
    }

    private fun drawScreen(canvas: Canvas, a: BoardEngine.Layout, screen: Int, dx: Float, record: Boolean) {
        a.leafXs.forEachIndexed { slot, leafX ->
            val li = screen * leavesPerPage + slot
            if (li < leaves.size) drawLeaf(canvas, a, leafX, leaves[li], dx, record, if (li == gapLeaf) gapAt else -1)
        }
    }

    private fun hasWidget(screen: Int) = (screen * leavesPerPage until (screen + 1) * leavesPerPage).any { li -> leaves.getOrNull(li)?.any { it is WidgetItem } == true }

    /** One of the two pages of a turn, in the chosen scroll effect (Settings, Home screen, Pages). [dx] is how far the page is from its place. */
    private fun drawTurning(canvas: Canvas, a: BoardEngine.Layout, screen: Int, dx: Float, w: Float, fx: BoardPageFx.Effect) {
        if (fx == BoardPageFx.Effect.STANDARD) { drawScreen(canvas, a, screen, dx, false); return }
        val pose = BoardPageFx.pose(fx, dx / w, w, height.toFloat(), pagePose)
        if (BoardPageFx.hidden(pose, w)) return
        val left = width - w
        val saved = if (pose.alpha < 1f) canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), BoardPageFx.alphaByte(pose.alpha)) else canvas.save()
        canvas.translate(pose.tx, pose.ty); canvas.scale(pose.sx, pose.sy, left + pose.px, pose.py)
        drawScreen(canvas, a, screen, 0f, false)
        canvas.restoreToCount(saved)
    }

    private fun drawLeaf(canvas: Canvas, a: BoardEngine.Layout, leafX: Double, page: List<BoardItem>, dx: Float, record: Boolean, gap: Int) {
        val pitchX = a.pitchX.toDouble(); val pitch = a.pitch.toDouble()
        var shown = 0
        val at = spotsOf(page.filter { !lifted(it) }, gap)
        page.forEach { item ->
            if (lifted(item)) return@forEach
            val place = at[BoardDragRules.slot(shown++, if (gap < at.size) gap else -1)]; val col = place.col; val row = place.row
            if (row >= gridRows) return@forEach                       // goes to the next page when the tile is dropped
            val placeX = dp(leafX + a.m + col * pitchX); val placeY = dp(a.top + row * pitch)
            val now = spot(item, placeX, placeY)
            val x = (now?.get(0) ?: placeX) + dx; val y = now?.get(1) ?: placeY
            if (item is WidgetItem) {
                val s = BoardFlow.Size(place.w, place.h); val w = widthOf(a, s); val h = dp(a.th + (s.h - 1) * a.pitch + a.label)
                // while it is pulled without snapping the widget itself is as big as the finger says; the places of the others follow the grid
                val free = stretch?.takeIf { it.first == item.id }
                if (free != null) widgets?.put(item.id, x, y, BoardWidgetRules.span(free.second, dp(a.pitchX), dp(a.t), gridCols, false), BoardWidgetRules.span(free.third, dp(a.pitch), dp(a.th + a.label), gridRows, false))
                else widgets?.put(item.id, x, y, w, h)
                if (record) hits.add(Hit(RectF(x, y, x + w, y + h), item, null, {}))
                return@forEach
            }
            val tw0 = dp(a.t); val th0 = dp(a.th)
            // a big icon fills its place in the grid but never runs into its neighbour or over its own name
            val names = a.label > 0 && showLabels
            val fit = BoardLiveSize.scale(iconScale, a.t.toFloat(), a.th.toFloat(), a.pitchX.toFloat(), a.pitch.toFloat(), if (names) 24f else 4f)
            val tw = tw0 * fit; val th = th0 * fit
            val txx = x + (tw0 - tw) / 2f; val tyy = y + (th0 - th) / 2f
            val turned = edit.isActive && jiggles && !reduceMotion && !homeLocked
            if (turned) { canvas.save(); canvas.rotate(BoardHomeIconStyle.jiggle(tokenOf(item), android.os.SystemClock.uptimeMillis()), txx + tw / 2f, tyy + th / 2f) }
            val settling = item === tidyItem
            if (settling) {
                val elapsed = android.os.SystemClock.uptimeMillis() - tidyStart
                val s = BoardTidy.scale(elapsed, tidyCollapse)
                canvas.save()
                canvas.scale(s, s, txx + tw / 2f, tyy + th / 2f)
                if (elapsed >= BoardTidy.ANIM_MS) tidyItem = null else postInvalidateOnAnimation()
            }
            val folder = tidyFolder; val last = tidyApp
            if (tidySpring.running && folder != null && last != null && isTidyTile(item)) {
                // the app tile at its normal size, the folder tile over it at the size of the spring
                tileFor(canvas, last.app, txx, tyy, tw, th)
                canvas.save()
                canvas.scale(tidySpring.value, tidySpring.value, txx + tw / 2f, tyy + th / 2f)
                drawFolderTile(canvas, folder, txx, tyy, tw, th)
                canvas.restore()
            } else drawItemTile(canvas, item, txx, tyy, tw, th)
            if (settling) canvas.restore()
            val rect = RectF(x, y, x + tw0, minOf(y + th0 + dp(28), y + dp(pitch)))     // tile and label, never into the next row
            if (pressed != null && abs(pressed!!.left - rect.left) < 1f && abs(pressed!!.top - rect.top) < 1f) invertTile(canvas, txx, tyy, tw, th)
            if (item === dropItem) {                      // the folder that would be made
                stroke.color = BoardTheme.rubric; stroke.strokeWidth = dp(3); val o = dp(5)
                canvas.drawRoundRect(txx - o, tyy - o, txx + tw + o, tyy + th + o, dp(8), dp(8), stroke)
            }
            if (a.label > 0 && showLabels) drawLabel(canvas, item.label, x + tw0 / 2f, maxOf(y + th0, tyy + th) + dp(7), dp(a.pitchX - 6))
            if (edit.isActive) drawPickMark(canvas, item, txx, tyy, tw, th)
            else if (BoardBadgePlaces.shows(badgePlaces, BoardBadgePlaces.Where.HOME, hasBadge(item))) drawBadge(canvas, txx + tw, tyy)      // a folder wears the badge of an app in it
            if (turned) canvas.restore()
            if (record) hits.add(Hit(rect, item, (item as? AppItem)?.app, {}))
        }
    }

    private fun drawItemTile(canvas: Canvas, item: BoardItem, x: Float, y: Float, w: Float, h: Float) {
        when (item) {
            is AppItem -> tileFor(canvas, item.app, x, y, w, h)
            is FolderItem -> drawFolderTile(canvas, item, x, y, w, h)
            is WidgetItem -> {}
            is ShortcutItem -> BoardArt.drawNativeTile(canvas, item.token, item.icon, x, y, w, h)
        }
    }

    private var folderPreview: String? = null; private var folderBack: BoardIconShape.Shape? = BoardIconShape.Shape.THEME
    private var folderAlpha = 255; private var folderScale = BoardFolderStyle.FULL_SCALE
    private fun drawFolderTile(canvas: Canvas, folder: FolderItem, x: Float, y: Float, w: Float, h: Float) {
        val back = folderBack
        if (back != null && folderAlpha > 0) {
            val layer = if (folderAlpha < 255) canvas.saveLayerAlpha(x - 2, y - 2, x + w + 2, y + h + 2, folderAlpha) else -1
            // a shape chosen for folders wins over the shape of all icons
            BoardArt.clipped(canvas, x, y, w, h, 1f, if (back == BoardIconShape.Shape.THEME) BoardArt.iconShape else back) { drawFolderFace(canvas, x, y, w, h) }
            if (layer >= 0) canvas.restoreToCount(layer)
        }
        val minis = BoardFolderStyle.minis(folderPreview, folder.apps.size, folderScale)
        for (k in minis.indices.reversed()) {
            val m = minis[k]; val app = folder.apps[k]; val s = m.size * w; val l = x + m.x * w; val t = y + (h - w) / 2 + m.y * w
            if (m.turn != 0f) { canvas.save(); canvas.rotate(m.turn, l + s / 2, t + s / 2) }
            BoardArt.drawApp(canvas, app.label, app.pkg, app.icon, l, t, s, s)
            if (m.turn != 0f) canvas.restore()
        }
    }
    /** Where the tile of a folder is, for its window to grow out of. */
    fun tileRect(item: BoardItem): RectF? { val a = currentLayout(); return hits.firstOrNull { it.item === item }?.rect?.let { RectF(it.left, it.top, it.left + dp(a.t), it.top + dp(a.th)) } }

    private fun drawFolderFace(canvas: Canvas, x: Float, y: Float, w: Float, h: Float) {
        // cream field + black edge + 1px bevel (highlight top-left, shade bottom-right) + 2x2 mini previews
        fill.shader = null; fill.color = case; canvas.drawRect(x + px1, y + px1, x + w - px1, y + h - px1, fill)
        fill.color = hiTok; canvas.drawRect(x + px1, y + px1, x + w - px1, y + 2 * px1, fill); canvas.drawRect(x + px1, y + px1, x + 2 * px1, y + h - px1, fill)
        fill.color = loTok; canvas.drawRect(x + px1, y + h - 2 * px1, x + w - px1, y + h - px1, fill); canvas.drawRect(x + w - 2 * px1, y + px1, x + w - px1, y + h - px1, fill)
        stroke.color = line; stroke.strokeWidth = px1; canvas.drawRect(x + px1 / 2, y + px1 / 2, x + w - px1 / 2, y + h - px1 / 2, stroke)
        // recessed preview well (1px dark groove), centered; the small icons are drawn over it
        if (folderPreview != null && folderPreview != "Grid") return
        val wellPad = w * 0.15f
        val wellX = x + wellPad; val wellY = y + wellPad; val wellW = w - 2 * wellPad; val wellH = h - 2 * wellPad
        stroke.color = loTok; stroke.strokeWidth = px1; canvas.drawRect(wellX, wellY, wellX + wellW, wellY + wellH, stroke)
    }

    private fun tileFor(canvas: Canvas, app: BoardApp, x: Float, y: Float, w: Float, h: Float) {
        val y = if (app === liftApp) y + iconLift else y
        BoardArt.drawApp(canvas, app.label, app.pkg, app.icon, x, y, w, h)
    }

    private fun hasBadge(item: BoardItem): Boolean = badgesEnabled && when (item) {
        is AppItem -> BoardNotifications.has(item.app.pkg)
        is FolderItem -> item.apps.any { BoardNotifications.has(it.pkg) }
        is WidgetItem, is ShortcutItem -> false
    }

    /** Red square notification dot (no count), 2px black edge + inner highlight, top-right overhang. */
    private fun drawBadge(canvas: Canvas, tileRight: Float, tileTop: Float, baseSize: Float = dp(14)) {
        val size = baseSize * badgeScale
        val left = tileRight - size + dp(8); val top = tileTop - dp(8)
        val badgeCol = if (badgeColorOverride != 0) badgeColorOverride else BoardTheme.rubric
        fill.shader = null; fill.color = badgeCol; canvas.drawRect(left, top, left + size, top + size, fill)
        fill.color = Color.parseColor("#FF7A6E")
        canvas.drawRect(left + 2 * px1, top + 2 * px1, left + size - 2 * px1, top + 3 * px1, fill)
        canvas.drawRect(left + 2 * px1, top + 2 * px1, left + 3 * px1, top + size - 2 * px1, fill)
        stroke.color = line; stroke.strokeWidth = 2 * px1; canvas.drawRect(left + px1, top + px1, left + size - px1, top + size - px1, stroke)
    }

    private fun drawDragging(canvas: Canvas, a: BoardEngine.Layout) {
        val tw = dp(a.t); val th = dp(a.th)
        val x = dragX - tw / 2; val y = dragY - th / 2
        val item = dragItem
        if (item is WidgetItem) { val s = sizeOf(item); val w = widthOf(a, s); val h = dp(a.th + (s.h - 1) * a.pitch + a.label); widgets?.put(item.id, dragX - w / 2, dragY - h / 2, w, h, true); return }
        if (item != null && isPicked(item)) {
            val group = items.filter { isPicked(it) && it !== item }.take(3)
            group.reversed().forEachIndexed { i, g -> val o = dp(6) * (group.size - i); drawItemTile(canvas, g, x + o, y + o, tw * 1.05f, th * 1.05f) }
        }
        if (item != null) drawItemTile(canvas, item, x, y, tw * 1.1f, th * 1.1f)
        else dragApp?.let { tileFor(canvas, it, x, y, tw * 1.1f, th * 1.1f) }
    }

    // ---- dock: shown or not, and its pages (Settings, Dock; BoardDockRules has the rules) ----
    private var dockSetup = BoardDockRules.Setup()
    private var dockPage = 0
    private var dockOut = 0f                       // 0 = in its place, 1 = out of the screen
    private var dockOff = 0f; private var dockFrom = 0f; private var dockSpeed = 0f; private var dockAt = 0L; private var dockSettles = false
    private var swipesDock = false
    private val dockArea = RectF()                 // where the pins are; a page is as wide (or high) as this
    // names under the dock icons (Settings, Dock, Icons; BoardDockLabels has the rules)
    private var dockLabels = BoardDockLabels.Look()
    private val dockLabelSpring = BoardTidySpring()           // 0 = icons alone, 1 = with names
    private val dockLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private fun readDockLabels(p: android.content.SharedPreferences) {
        val look = BoardDockLabels.look(p.all); val to = if (look.shown) 1f else 0f; val now = android.os.SystemClock.uptimeMillis()
        if (width == 0 || reduceMotion) { dockLabelSpring.start(to, to, now); dockLabelSpring.step(now + BoardTidySpring.DURATION_MS) }
        else if (look.shown != dockLabels.shown) { if (dockLabelSpring.running) dockLabelSpring.retarget(to, now) else dockLabelSpring.start(dockLabelSpring.value, to, now) }
        dockLabels = look
        val dk = look.font
        dockLabelPaint.typeface = BoardHomeIconStyle.family(BoardLookFeel.fontFor(dk, BoardLookFeel.now))?.let { Typeface.create(it, Typeface.NORMAL) } ?: uiFont
    }
    /** A pin in its slot: the icon, smaller when its name stands under it. */
    private fun drawPin(canvas: Canvas, app: BoardApp, x: Float, y: Float, w: Float, h: Float) {
        val t = dockLabelSpring.value
        if (t <= 0f) { tileFor(canvas, app, x, y, w, h); return }
        val gap = dp(3); val want = dp(11) * minOf(fontScale, 1.3f)
        val size = BoardDockLabels.textSize(BoardLookFeel.textSize(want, BoardLookFeel.now.scale, Float.MAX_VALUE), h, h, gap)
        val high = BoardDockLabels.icon(h, BoardDockLabels.labelled(h, h, size, gap), t); val wide = high * w / h
        tileFor(canvas, app, x + (w - wide) / 2, y, wide, high)
        val ink = BoardDockLabels.ink(dockLabels.color, BoardTheme.railInk)
        dockLabelPaint.textSize = size; val room = w + dp(10); var name = app.label
        while (name.length > 2 && dockLabelPaint.measureText(name) > room) name = name.dropLast(if (name.endsWith("…")) 2 else 1) + "…"
        val base = y + h - dp(1); val alpha = (t * 255).roundToInt().coerceIn(0, 255)
        val noBar = !BoardDockLook.barVisible(dockBgOn, pickedUp)
        if (BoardWallpaperSource.needsPlate(wallMode)) {
            val half = dockLabelPaint.measureText(name) / 2 + dp(4)
            platePaint.alpha = alpha
            canvas.drawRoundRect(x + w / 2 - half, base - size * .86f, x + w / 2 + half, base + size * .24f, dp(4), dp(4), platePaint)
            dockLabelPaint.color = labelPlateInk; dockLabelPaint.alpha = alpha
        } else if (noBar) {
            val half = dockLabelPaint.measureText(name) / 2 + dp(4)
            dockLabelPaint.color = BoardDockLabels.backing(ink, BoardTheme.railFill, Color.WHITE, Color.BLACK) { a, b -> androidx.core.graphics.ColorUtils.calculateContrast(a, b) }; dockLabelPaint.alpha = alpha
            canvas.drawRoundRect(x + w / 2 - half, base - size * .86f, x + w / 2 + half, base + size * .24f, dp(4), dp(4), dockLabelPaint)
        }
        dockLabelPaint.color = ink; dockLabelPaint.alpha = alpha
        canvas.drawText(name, x + w / 2, base, dockLabelPaint)
    }

    private fun dockPerPage(a: BoardEngine.Layout) = if (a.shelf == "rail") 6 else 4
    private fun dockWay() = maxOf(1f, if (currentLayout().shelf == "rail") dockArea.height() else dockArea.width())
    private fun releaseDock(speed: Float) {
        if (reduceMotion) { dockOff = 0f; invalidate(); return }
        dockFrom = dockOff; dockSpeed = speed; dockAt = System.nanoTime(); dockSettles = true; postInvalidateOnAnimation()
    }
    private fun turnDock(to: Int, by: Int) { if (to == dockPage) { releaseDock(0f); return }; dockPage = to; dockOff += by * dockWay(); releaseDock(0f); lastA11yKey = "" }
    /** The slide of the dock and of its pages, one frame on. */
    private fun stepDock() {
        val to = BoardDockRules.slide(dockSetup.shown)
        if (dockOut != to) { dockOut = if (reduceMotion) to else BoardDragRules.glide(dockOut, to, 1 / 60f); if (abs(dockOut - to) < 0.004f) { dockOut = to; lastA11yKey = "" }; postInvalidateOnAnimation() }
        if (!dockSettles) return
        val t = (System.nanoTime() - dockAt) / 1e9f; dockOff = BoardPaging.spring(dockFrom, dockSpeed, t)
        if (t > 0.9f || t > 0.12f && abs(dockOff) < 0.6f) { dockOff = 0f; dockSettles = false } else postInvalidateOnAnimation()
    }
    /** The pins of the page shown and, while the finger moves them, of the one beside it. [draw] gets the pin, its slot and the shift. */
    private fun dockPins(canvas: Canvas, a: BoardEngine.Layout, draw: (BoardApp, Int, Float, Boolean) -> Unit) {
        val pages = dockSetup.pages
        if (pages <= 1) { pins.forEachIndexed { i, p -> draw(p, i, 0f, true) }; return }
        fun page(n: Int, shift: Float, live: Boolean) { val at = BoardDockRules.slice(pins.size, dockPerPage(a), n); for (i in at) draw(pins[i], i - at.first, shift, live) }
        canvas.save(); canvas.clipRect(dockArea)
        page(dockPage, dockOff, dockOff == 0f)
        if (dockOff != 0f) { val by = if (dockOff > 0) -1 else 1; val n = BoardDockRules.turn(dockPage, by, pages, dockSetup.infinite); if (n != dockPage) page(n, dockOff + by * dockWay(), false) }
        canvas.restore()
    }
    /** The dots of the dock pages; a tap turns the page. */
    private fun drawDockDots(canvas: Canvas, cx: Float, cy: Float, upright: Boolean) {
        val n = dockSetup.pages; if (!BoardDockRules.showsIndicator(n)) return
        val step = dp(11); val r = dp(3)
        for (i in 0 until n) {
            val o = (i - (n - 1) / 2f) * step; fill.shader = null
            fill.color = line; canvas.drawCircle(if (upright) cx else cx + o, if (upright) cy + o else cy, r + px1, fill)
            fill.color = if (i == dockPage) BoardLookFeel.now.accent ?: BoardTheme.rubric else Color.WHITE; canvas.drawCircle(if (upright) cx else cx + o, if (upright) cy + o else cy, r, fill)
        }
        val half = maxOf(dp(24), n * step / 2); val t = dp(24)
        hits.add(0, Hit(if (upright) RectF(cx - dp(12), cy - half, cx + t, cy + half) else RectF(cx - half, cy - t, cx + half, cy + dp(9)), null, null, {
            val to = BoardDockRules.tapTurn(dockPage, n, dockSetup.infinite); turnDock(to, if (to == dockPage - 1) -1 else 1)
        }, BoardDockRules.pageLabel(dockPage, n)))
    }

    private fun drawRail(canvas: Canvas, a: BoardEngine.Layout) {
        if (a.shelf != "rail") return
        val paged = dockSetup.pages > 1
        val slots = if (paged) dockPerPage(a) else pins.size
        val n = slots
        val topPad = 12; val sepBlock = 37; val azGap = 12
        var gap = 12
        val maxLen = a.H - BoardEngine.STATUS - a.underRail - 8
        // size icons so all pins + the A-Z key fit the rail height
        var size = 64
        if (n > 0) {
            size = ((maxLen - (n - 1) * gap - (topPad + sepBlock + azGap)) / (n + 1)).coerceIn(30, 64)
            size = (size * dockScale).toInt().coerceIn(26, (maxLen / (n + 1)).coerceAtMost(80))
            if (size <= 34) gap = 8
        }
        val tileH = size; val tileW = (size * 60f / 64f)
        var len = topPad
        val offs = ArrayList<Int>()
        for (i in 0 until n) { offs.add(len); len += size + if (i < n - 1) gap else 0 }
        val sep = len + 12; len += sepBlock
        val az = len; len += size + azGap
        val x = 12
        val y = (BoardEngine.STATUS + a.H - a.underRail - len) / 2
        val px = dp(x); val py = dp(y); val pw = dp(88); val ph = dp(len)
        railRect.set(px, py, px + pw, py + ph)
        if (BoardDockLook.barVisible(dockBgOn, pickedUp)) {
            fill.shader = null; fill.color = line
            // a style kit paints its own panel; the built-in bar is drawn only when no kit did
            if (!BoardKitArt.panel(canvas, px, py, px + pw, py + ph, density, BoardTheme.railFill)) {
            canvas.drawRect(px + 3 * px1, py + 3 * px1, px + pw + 3 * px1, py + ph + 3 * px1, fill)
            fill.color = BoardTheme.railFill; canvas.drawRect(px, py, px + pw, py + ph, fill)
            fill.color = BoardTheme.railHi; canvas.drawRect(px + px1, py + px1, px + pw - px1, py + 2 * px1, fill); canvas.drawRect(px + px1, py + px1, px + 2 * px1, py + ph - px1, fill)
            fill.color = BoardTheme.railLo; canvas.drawRect(px + px1, py + ph - 2 * px1, px + pw - px1, py + ph - px1, fill); canvas.drawRect(px + pw - 2 * px1, py + px1, px + pw - px1, py + ph - px1, fill)
            stroke.color = line; stroke.strokeWidth = px1; canvas.drawRect(px + px1 / 2, py + px1 / 2, px + pw - px1 / 2, py + ph - px1 / 2, stroke)
            }
        }
        val tileX = x + (88 - tileW) / 2f
        dockArea.set(px, dp(y + topPad) - dp(6), px + pw, dp(y + sep) - dp(4))
        drawDockDots(canvas, px + pw + dp(10), dockArea.centerY(), true)
        dockPins(canvas, a) { app, i, shift, live ->
            val tx = dp(tileX); val ty = dp(y + offs[i]) + shift
            drawPin(canvas, app, tx, ty, dp(tileW), dp(tileH))
            if (badgesEnabled && BoardBadgePlaces.shows(badgePlaces, BoardBadgePlaces.Where.DOCK, BoardNotifications.has(app.pkg))) drawBadge(canvas, tx + dp(tileW), ty, dp(12))
            if (live) hits.add(Hit(RectF(tx, ty, tx + dp(tileW), ty + dp(tileH)), null, app, {}))
        }
        stroke.color = BoardTheme.railLo; stroke.strokeWidth = px1; stroke.pathEffect = android.graphics.DashPathEffect(floatArrayOf(2 * px1, 2 * px1), 0f)
        canvas.drawLine(dp(x + 24), dp(y + sep), dp(x + 24) + dp(40), dp(y + sep), stroke); stroke.pathEffect = null
        val ax = dp(tileX); val ay = dp(y + az); val aw = dp(tileW); val ah = dp(tileH)
        fill.color = BoardTheme.railFill; canvas.drawRect(ax, ay, ax + aw, ay + ah, fill)
        stroke.color = line; stroke.strokeWidth = 2 * px1; canvas.drawRect(ax, ay, ax + aw, ay + ah, stroke)
        txt.color = BoardTheme.railInk; txt.textAlign = Paint.Align.CENTER; txt.textSize = dp(size * 0.34f); canvas.drawText("A–Z", ax + aw / 2, ay + ah / 2 + dp(size * 0.13f), txt)
        hits.add(Hit(RectF(ax, ay, ax + aw, ay + ah), null, null, onAz))
    }

    /** Tile height of the bottom dock in dp: all pins and the A-Z key fit the width. */
    private fun dockTile(a: BoardEngine.Layout): Float {
        val count = (if (dockSetup.pages > 1) dockPerPage(a) else pins.size) + 1 // + A-Z
        val barMax = a.usable.toFloat() - 2 * 24f
        val fit = (barMax - (count - 1) * 16f - 20f) / count
        val clear = a.H - a.underShelf - 28f - (a.top + a.leafH)       // room for the dock below the last row of tiles
        // the size setting scales what is shown at 100 percent (it was applied before the 80 dp limit, so wide screens never changed)
        return (fit.coerceAtMost(80f) * dockScale).coerceIn(32f, minOf(barMax / count, maxOf(80f, minOf(104f, clear))))
    }

    /** The dock as a horizontal bar near the bottom — used on tall screens (phones, folded/portrait). */
    private fun drawBottomDock(canvas: Canvas, a: BoardEngine.Layout) {
        if (a.shelf != "bottom") return
        val usableW = a.usable.toFloat(); val gap = 16f; val sepW = 20f
        val size = dockTile(a)
        val tileH = size; val tileW = size * 60f / 64f
        // sequential layout (dp): pins, dashed sep, A-Z
        val xs = ArrayList<Float>(); var cur = 0f
        repeat(if (dockSetup.pages > 1) dockPerPage(a) else pins.size) { xs.add(cur); cur += tileW + gap }
        val sepX = cur; cur += sepW + gap
        val azX = cur; cur += tileW
        val contentW = cur
        val barW = contentW + 24f; val barH = tileH + 20f
        val barX = a.left + (usableW - barW) / 2f
        val barY = a.H - a.underShelf - barH - 8f
        val innerX = barX + 12f; val ty = barY + (barH - tileH) / 2f
        // bar: hard shadow + cream fill + bevel + black edge (mirrors the rail)
        val bx = dp(barX); val by = dp(barY); val bw = dp(barW); val bh = dp(barH)
        if (BoardDockLook.barVisible(dockBgOn, pickedUp)) {
            fill.shader = null; fill.color = line
            // a style kit paints its own panel; the built-in bar is drawn only when no kit did
            if (!BoardKitArt.panel(canvas, bx, by, bx + bw, by + bh, density, BoardTheme.railFill)) {
            canvas.drawRect(bx + 3 * px1, by + 3 * px1, bx + bw + 3 * px1, by + bh + 3 * px1, fill)
            fill.color = BoardTheme.railFill; canvas.drawRect(bx, by, bx + bw, by + bh, fill)
            fill.color = BoardTheme.railHi; canvas.drawRect(bx + px1, by + px1, bx + bw - px1, by + 2 * px1, fill); canvas.drawRect(bx + px1, by + px1, bx + 2 * px1, by + bh - px1, fill)
            fill.color = BoardTheme.railLo; canvas.drawRect(bx + px1, by + bh - 2 * px1, bx + bw - px1, by + bh - px1, fill); canvas.drawRect(bx + bw - 2 * px1, by + px1, bx + bw - px1, by + bh - px1, fill)
            stroke.color = line; stroke.strokeWidth = px1; canvas.drawRect(bx + px1 / 2, by + px1 / 2, bx + bw - px1 / 2, by + bh - px1 / 2, stroke)
            }
        }
        railRect.set(bx, by, bx + bw, by + bh)             // an app dropped here is pinned, a pin dropped here stays
        dockArea.set(bx + dp(4), by, dp(innerX + sepX) - dp(2), by + bh)
        drawDockDots(canvas, bx + bw / 2, by - dp(9), false)
        dockPins(canvas, a) { app, i, shift, live ->
            val tx = dp(innerX + xs[i]) + shift; val tyy = dp(ty)
            drawPin(canvas, app, tx, tyy, dp(tileW), dp(tileH))
            if (badgesEnabled && BoardBadgePlaces.shows(badgePlaces, BoardBadgePlaces.Where.DOCK, BoardNotifications.has(app.pkg))) drawBadge(canvas, tx + dp(tileW), tyy, dp(12))
            if (live) hits.add(Hit(RectF(tx, tyy, tx + dp(tileW), tyy + dp(tileH)), null, app, {}))
        }
        // dashed vertical separator
        stroke.color = BoardTheme.railLo; stroke.strokeWidth = px1; stroke.pathEffect = android.graphics.DashPathEffect(floatArrayOf(2 * px1, 2 * px1), 0f)
        canvas.drawLine(dp(innerX + sepX + sepW / 2), dp(ty + 8), dp(innerX + sepX + sepW / 2), dp(ty + tileH - 8), stroke); stroke.pathEffect = null
        // A-Z key
        val ax = dp(innerX + azX); val ay = dp(ty); val aw = dp(tileW); val ah = dp(tileH)
        fill.color = BoardTheme.railFill; canvas.drawRect(ax, ay, ax + aw, ay + ah, fill)
        stroke.color = line; stroke.strokeWidth = 2 * px1; canvas.drawRect(ax, ay, ax + aw, ay + ah, stroke)
        txt.color = BoardTheme.railInk; txt.textAlign = Paint.Align.CENTER; txt.textSize = dp(size * 0.34f)
        canvas.drawText("A–Z", ax + aw / 2, ay + ah / 2 + dp(size * 0.13f), txt)
        hits.add(Hit(RectF(ax, ay, ax + aw, ay + ah), null, null, onAz))
    }

    private val fontScale get() = resources.configuration.fontScale.coerceIn(1f, 1.5f)

    private fun drawLabel(canvas: Canvas, name: String, cx: Float, top: Float, maxW: Float) {
        val own = labelFont ?: return drawLabelIn(canvas, name, cx, top, maxW)
        txt.typeface = own
        drawLabelIn(canvas, name, cx, top, maxW); txt.typeface = uiFont
    }
    private fun drawLabelIn(canvas: Canvas, name: String, cx: Float, top: Float, maxW: Float) {
        val today = BoardFontScale.scaled(dp(12), fontScale) * labelScale
        val a = currentLayout()                                       // names grow into the free space above the next row, not over it
        txt.textAlign = Paint.Align.CENTER; txt.textSize = BoardLookFeel.textSize(today, BoardLookFeel.now.scale, BoardLookFeel.room(dp(a.pitch - a.th - 8), labelLines))
        val fontScale = fontScale * txt.textSize / today
        val tint = if (labelColorOverride != 0) labelColorOverride else (if (labelBg == "None") BoardKitArt.homeInk() else null) ?: ink
        wrapLabel(name, maxW).take(labelLines).forEachIndexed { i, ln ->
            val baseline = top + dp(11) * fontScale + i * dp(13) * fontScale
            val tw2 = txt.measureText(ln); val padX = dp(5); val padY = dp(2)
            val l = cx - tw2 / 2 - padX; val r = cx + tw2 / 2 + padX
            val tp2 = baseline - dp(9) * fontScale - padY; val bt = baseline + dp(3) + padY
            if (BoardWallpaperSource.needsPlate(wallMode)) {
                fill.shader = null; fill.color = labelPlate
                canvas.drawRoundRect(l, tp2, r, bt, (bt - tp2) / 2, (bt - tp2) / 2, fill)
                stroke.color = line; stroke.strokeWidth = px1
                canvas.drawRoundRect(l, tp2, r, bt, (bt - tp2) / 2, (bt - tp2) / 2, stroke)
            } else if (labelBg != "None") {
                fill.shader = null; fill.color = paper
                if (labelBg == "Pill") canvas.drawRoundRect(l, tp2, r, bt, (bt - tp2) / 2, (bt - tp2) / 2, fill)
                else canvas.drawRect(l, tp2, r, bt, fill)
                stroke.color = line; stroke.strokeWidth = px1
                if (labelBg == "Pill") canvas.drawRoundRect(l, tp2, r, bt, (bt - tp2) / 2, (bt - tp2) / 2, stroke)
                else canvas.drawRect(l, tp2, r, bt, stroke)
            } else if (labelBg == "None" && BoardKitArt.look() == KitLook.HARD) {
                val half = txt.measureText(ln) / 2 + dp(3); fill.shader = null; fill.color = paper
                canvas.drawRect(cx - half, baseline - dp(10) * fontScale, cx + half, baseline + dp(3), fill)
            }
            if (labelShadow && labelBg == "None" && !BoardWallpaperSource.needsPlate(wallMode)) {
                txt.color = BoardKitArt.homeHalo() ?: halo
                for (dx in intArrayOf(-1, 0, 1)) for (dy in intArrayOf(-1, 0, 1)) if (dx != 0 || dy != 0) canvas.drawText(ln, cx + dx * px1, baseline + dy * px1, txt)
            }
            txt.color = if (BoardWallpaperSource.needsPlate(wallMode)) labelPlateInk else tint
            canvas.drawText(ln, cx, baseline, txt)
        }
    }

    private fun wrapLabel(name: String, maxW: Float): List<String> {
        if (txt.measureText(name) <= maxW) return listOf(name)
        val words = name.split(" ")
        if (words.size >= 2) {
            var i = 1
            while (i < words.size && txt.measureText(words.subList(0, i + 1).joinToString(" ")) <= maxW) i++
            return listOf(ellipsize(words.subList(0, i).joinToString(" "), maxW), ellipsize(words.subList(i, words.size).joinToString(" "), maxW))
        }
        return listOf(ellipsize(name, maxW))
    }

    private fun ellipsize(s: String, maxW: Float): String {
        if (txt.measureText(s) <= maxW) return s
        var t = s; while (t.isNotEmpty() && txt.measureText("$t…") > maxW) t = t.dropLast(1); return "$t…"
    }

    private fun invertTile(canvas: Canvas, x: Float, y: Float, w: Float, h: Float) = BoardArt.clipped(canvas, x, y, w, h) { invertFace(canvas, x, y, w, h) }
    private fun invertFace(canvas: Canvas, x: Float, y: Float, w: Float, h: Float) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val p = Paint(); p.blendMode = android.graphics.BlendMode.DIFFERENCE; p.color = Color.WHITE; canvas.drawRect(x, y, x + w, y + h, p)
        } else { fill.shader = null; fill.color = Color.argb(70, 0, 0, 0); canvas.drawRect(x, y, x + w, y + h, fill) }
    }
    // ---- the page marks (Settings, Home screen, Page indicator): rules in BoardPageIndicator ----
    private var marks = BoardPageIndicator.Look()
    private var marksPlaced = false                                    // no place chosen yet: they stay where they always were
    private val marksRect = RectF(); private val marksHit = RectF()
    private var scrubs = false; private var thumb = -1f                // the finger is on the marks; where the thumb of Line is, in pages
    private val marksPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var marksText = ""; private var marksTextFor = -1

    private fun placeMarks(a: BoardEngine.Layout) {
        marksHit.setEmpty()
        val n = screens; if (!BoardPageIndicator.draws(marks.style, n)) return
        marksPaint.typeface = txt.typeface; marksPaint.textSize = dp(12) * fontScale
        if (marksTextFor != page * 1000 + n) { marksTextFor = page * 1000 + n; marksText = BoardPageIndicator.numbers(page, n) }
        val left = dp(a.left); val room = width - left - dp(32); val least = BoardA11yTargets.minPx(resources.displayMetrics.density).toFloat()
        val w = if (marks.style == BoardPageIndicator.Style.LINE) minOf(n * dp(18), room) else BoardPageIndicator.width(marks.style, n, dp(5), marksPaint.measureText(marksText) + dp(8), room)
        val h = BoardPageIndicator.height(marks.style, dp(5), marksPaint.textSize * 1.4f, least)
        val cy = when {
            marks.place == BoardPageIndicator.Place.TOP -> dp(BoardEngine.STATUS) + dp(5)
            (marksPlaced || marks.style != BoardPageIndicator.Style.DOTS) && a.shelf != "rail" -> height - dockGap() - dp(9)
            else -> height - dp(a.underRail) - dp(10)
        }
        val x = BoardPageIndicator.left(left, width.toFloat(), w); marksRect.set(x, cy - h / 2, x + w, cy + h / 2)
        val hw = BoardPageIndicator.hitWidth(w, least, room); val hx = BoardPageIndicator.left(left, width.toFloat(), hw); marksHit.set(hx, cy - h / 2, hx + hw, cy + h / 2)
    }

    private fun drawMarks(canvas: Canvas, a: BoardEngine.Layout) {
        placeMarks(a); if (marksHit.isEmpty) return
        val n = screens; val step = BoardPageIndicator.step(marksRect.width(), n); val y = marksRect.centerY()
        val on = BoardLookFeel.now.accent ?: Color.WHITE; val off = Color.argb(90, 255, 255, 255); fill.shader = null
        when (marks.style) {
            BoardPageIndicator.Style.DOTS -> { val r0 = minOf(dp(3), step * .4f); for (i in 0 until n) { fill.color = if (i == page) on else off; canvas.drawCircle(marksRect.left + (i + .5f) * step, y, r0, fill) } }
            BoardPageIndicator.Style.LINE -> {
                val at = (page - pageOff / pageWay()).coerceIn(0f, n - 1f)                       // goes with the pages while they move
                if (scrubs && moved) { /* the thumb is under the finger */ }
                else if (thumb < 0f || reduceMotion || abs(thumb - at) < .02f) thumb = -1f
                else { thumb += (at - thumb) * .3f; postInvalidateOnAnimation() }
                val t = if (thumb < 0f) at else thumb
                fill.color = off; canvas.drawRoundRect(marksRect.left, y - dp(1.5), marksRect.right, y + dp(1.5), dp(1.5), dp(1.5), fill)
                fill.color = on; canvas.drawRoundRect(marksRect.left + t * step, y - dp(2.5), marksRect.left + (t + 1) * step, y + dp(2.5), dp(2.5), dp(2.5), fill)
            }
            BoardPageIndicator.Style.NUMBERS -> {
                val h = marksPaint.textSize * .75f; fill.color = BoardTheme.paper; canvas.drawRoundRect(marksRect.left, y - h, marksRect.right, y + h, h, h, fill)
                marksPaint.color = BoardTheme.ink; canvas.drawText(marksText, marksRect.centerX(), y - (marksPaint.ascent() + marksPaint.descent()) / 2, marksPaint)
            }
            BoardPageIndicator.Style.NONE -> {}
        }
    }

    /** The finger is at [x] on the marks: the home goes to that page. */
    private fun scrubTo(x: Float) {
        thumb = (BoardPageIndicator.fraction(x, marksRect.left, marksRect.width()) * screens - .5f).coerceIn(0f, screens - 1f)
        val to = BoardPageIndicator.pageAt(x, marksRect.left, marksRect.width(), screens)
        if (to != page) { pageOff = 0f; startPage(to, if (to > page) 1 else -1); if (hapticsOn) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
        invalidate()
    }
}

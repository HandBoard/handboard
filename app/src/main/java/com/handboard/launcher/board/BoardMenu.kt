package com.handboard.launcher.board

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max

/** Board-style long-press menu: a cream panel with pixel action rows and inverted press selection. */
class BoardMenu(private val act: Activity, private val root: FrameLayout) {

    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d).toInt()
    private val uiFont = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private val paper get() = BoardTheme.paper
    private val ink get() = BoardTheme.ink
    private val rubric get() = BoardTheme.rubric
    private var overlay: View? = null
    val isOpen get() = overlay != null

    var onPin: (BoardApp) -> Unit = {}
    var onRename: (BoardApp) -> Unit = {}
    var onHide: (BoardApp) -> Unit = {}
    var onSelect: (BoardApp) -> Unit = {}
    var onChangeIcon: (BoardApp) -> Unit = {}
    /** What is shown (Settings, Home icons, Long-press menu). */
    var style: () -> BoardHomeIconStyle.Menu = { BoardHomeIconStyle.Menu() }

    /** [own] are extra rows of the place the menu was opened from. */
    fun show(app: BoardApp, x: Float, y: Float, shortcuts: List<Pair<String, () -> Unit>> = emptyList(), own: List<Pair<String, () -> Unit>> = emptyList(), ownOnly: Boolean = false) {
        hide()
        val scrim = FrameLayout(act)
        scrim.setOnClickListener { hide() }

        val panel = LinearLayout(act)
        panel.orientation = LinearLayout.VERTICAL
        // hard offset drop shadow (no blur): black layer bottom-right, cream face top-left
        val shadow = GradientDrawable().apply { setColor(Color.BLACK) }
        val face = GradientDrawable().apply { setColor(paper); setStroke(dp(2), Color.BLACK) }
        panel.background = BoardKitArt.window(d) ?: android.graphics.drawable.LayerDrawable(arrayOf(shadow, face)).apply {
            setLayerInset(0, dp(3), dp(3), 0, 0)
            setLayerInset(1, 0, 0, dp(3), dp(3))
        }
        panel.setPadding(0, 0, dp(3), dp(3))
        panel.elevation = 0f

        fun row(text: String, danger: Boolean = false, action: () -> Unit) {
            val tv = TextView(act)
            tv.text = text; tv.typeface = uiFont; tv.textSize = 15f
            tv.setTextColor(if (danger) rubric else ink)
            tv.gravity = Gravity.CENTER_VERTICAL
            tv.setPadding(dp(16), 0, dp(24), 0)
            // MIN_TARGET_DP: menu entry touch target 48 dp.
            tv.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, max(dp(BoardA11yTargets.MIN_TARGET_DP), dp(44)))
            tv.setOnClickListener { hide(); action() }
            // inverted press feel
            tv.setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> { v.setBackgroundColor(ink); (v as TextView).setTextColor(paper) }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        v.setBackgroundColor(Color.TRANSPARENT); (v as TextView).setTextColor(if (danger) rubric else ink)
                    }
                }
                false
            }
            panel.addView(tv)
        }

        // the app's own shortcuts (up to 4), then a divider
        val shows = style()
        if (ownOnly) own.forEach { (label, go) -> row(label) { go() } }            // something that is no app: a shortcut
        if (!ownOnly) {
        if (shortcuts.isNotEmpty() && shows.shortcuts > 0) {
            shortcuts.take(shows.shortcuts).forEach { (label, go) -> row(label) { go() } }
            val sdiv = View(act); sdiv.setBackgroundColor(Color.BLACK)
            panel.addView(sdiv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) })
        }
        row("Open") { app.launch(null) }
        row("Pin to dock") { onPin(app) }
        if (shows.select) row("Select several") { onSelect(app) }
        row("Rename") { onRename(app) }
        row("Change icon") { onChangeIcon(app) }
        own.forEach { (label, go) -> row(label) { go() } }
        row("Hide app") { onHide(app) }
        if (shows.info) row("App info") {
            runCatching { act.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        // hairline divider before the destructive action (classic Mac menu)
        val div = View(act); div.setBackgroundColor(Color.BLACK)
        panel.addView(div, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) })
        row("Uninstall", danger = true) {
            runCatching { act.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        }

        val pw = dp(240)
        // measured first, then placed: next to the finger, moved only as far as needed to be all on screen; a long menu scrolls
        val scroll = android.widget.ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(panel) }
        val edge = dp(8); val maxH = root.height - 2 * edge
        scroll.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST))
        val ph = scroll.measuredHeight
        val lp = FrameLayout.LayoutParams(pw, ph)
        lp.leftMargin = BoardMenuFit.left(x.toInt(), pw, root.width, edge)
        lp.topMargin = BoardMenuFit.top(y.toInt(), ph, root.height, edge)
        scrim.addView(scroll, lp)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
    }

    fun hide() { overlay?.let { root.removeView(it) }; overlay = null }
}

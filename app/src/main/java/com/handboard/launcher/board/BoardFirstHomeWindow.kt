package com.handboard.launcher.board

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** The Quick setup card: one short question per screen. It covers only the lower part, so the real home shows each choice at once. */
class BoardFirstHomeWindow(private val act: Activity, private val root: FrameLayout) {
    /** One running setup. It outlives the restart of the screen that a new theme needs. */
    class Setup(val first: Boolean, val theme: String, val size: BoardFirstHome.Size?, val before: Map<String, Any?>) {
        var choices = BoardFirstHome.Choices()
        var at = 0
        val screens get() = BoardFirstHome.screens(!first)
    }

    private val d = act.resources.displayMetrics.density
    private fun dpi(v: Number) = (v.toFloat() * d).toInt()
    private val font = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private var card: LinearLayout? = null
    private var setup: Setup? = null
    private var themes: List<Pair<String, String>> = emptyList()
    private var preview: (Setup) -> Unit = {}
    private var finish: (Setup, Boolean) -> Unit = { _, _ -> }
    val isOpen get() = card != null

    fun show(s: Setup, themes: List<Pair<String, String>>, preview: (Setup) -> Unit, finish: (Setup, Boolean) -> Unit) {
        hide(); setup = s; this.themes = themes; this.preview = preview; this.finish = finish
        val c = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(18), dpi(14), dpi(21), dpi(17)); setOnClickListener {}
            background = BoardKitArt.window(d) ?: GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val inset = root.rootWindowInsets?.let { androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(it).getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()).bottom } ?: 0
        root.addView(c, FrameLayout.LayoutParams(minOf(root.width - dpi(24), dpi(420)), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = inset + dpi(10) })
        card = c; fill(); BoardAnim.growIn(c)
    }

    fun hide() { card?.let { root.removeView(it) }; card = null; setup = null }
    fun skip() = end(false)
    /** One screen back; on the first one it is the same as Skip. */
    fun back() { val s = setup ?: return; if (s.at > 0) { s.at--; fill() } else skip() }
    private fun end(keep: Boolean) { val s = setup ?: return; hide(); finish(s, keep) }

    private fun fill() {
        val c = card ?: return; val s = setup ?: return
        c.removeAllViews()
        c.addView(text(BoardFirstHome.title(s.at, s.screens.size), 13f))
        c.addView(text(s.screens[s.at].heading, 18f), wide().apply { topMargin = dpi(4) })
        val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        fun option(label: String, on: Boolean, change: (BoardFirstHome.Choices) -> BoardFirstHome.Choices) =
            list.addView(button(label, on) { s.choices = change(s.choices); fill(); preview(s) }.apply { isSelected = on }, wide().apply { topMargin = dpi(6) })
        when (s.screens[s.at]) {
            BoardFirstHome.Screen.THEME -> themes.forEach { (id, name) -> option(name, (s.choices.theme ?: s.theme) == id) { it.copy(theme = id) } }
            BoardFirstHome.Screen.SIZE -> BoardFirstHome.Size.values().forEach { v -> option(v.label, (s.choices.size ?: s.size) == v) { it.copy(size = v) } }
            BoardFirstHome.Screen.APPS -> BoardFirstHome.Apps.values().forEach { v -> option(v.label, (s.choices.apps ?: BoardFirstHome.Apps.ALL) == v) { it.copy(apps = v) } }
        }
        val room = (root.height * .5f).toInt() - dpi(130)
        val scroll = object : ScrollView(act) {
            override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(room.coerceAtLeast(dpi(56)), MeasureSpec.AT_MOST))
        }
        scroll.addView(list); c.addView(scroll, wide().apply { topMargin = dpi(6) })
        val on = (0 until list.childCount).map { list.getChildAt(it) }.firstOrNull { it.isSelected }
        if (on != null) scroll.post { scroll.scrollTo(0, (on.top - dpi(60)).coerceAtLeast(0)) }          // the current choice is in sight
        val last = s.at == s.screens.size - 1
        val foot = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
        foot.addView(button("Skip setup", false) { skip() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        foot.addView(button(if (last) "Done" else "Next", true) { if (last) end(true) else { s.at++; fill() } }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dpi(8) })
        c.addView(foot, wide().apply { topMargin = dpi(12) })
    }

    private fun wide() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun text(s: String, size: Float) = TextView(act).apply { text = s; typeface = font; textSize = size; setTextColor(BoardTheme.ink) }
    private fun button(s: String, strong: Boolean, onClick: () -> Unit) = text(s, 14f).apply {
        gravity = Gravity.CENTER; minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); setPadding(dpi(10), dpi(6), dpi(10), dpi(6))
        setTextColor(BoardKitArt.buttonInk(strong) ?: if (strong) BoardTheme.paper else BoardTheme.ink)
        background = BoardKitArt.button(d, strong) ?: GradientDrawable().apply { setColor(if (strong) BoardTheme.ink else BoardTheme.case); setStroke(dpi(2), Color.BLACK) }
        setOnClickListener { onClick() }
    }
}

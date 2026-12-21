package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Board Settings: a cream window with Chicago rows. Only rows that actually do something ship
 * (handover: never a dead row). Appearance (night), Home (labels), Layout reset, Backup/Restore, About.
 */
class BoardSettings(private val act: Activity, private val root: android.widget.FrameLayout) {

    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d)
    private val chicago = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.active.font) }.getOrDefault(Typeface.MONOSPACE)
    private var overlay: View? = null
    val isOpen get() = overlay != null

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
    var version: String = ""

    fun show() {
        hide()
        val scrim = android.widget.FrameLayout(act)
        scrim.setBackgroundColor(BoardTheme.scrim)
        scrim.setOnClickListener { hide() }

        val win = LinearLayout(act); win.orientation = LinearLayout.VERTICAL; win.setOnClickListener {}
        win.background = android.graphics.drawable.LayerDrawable(arrayOf(
            android.graphics.drawable.GradientDrawable().apply { setColor(Color.BLACK) },
            android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dp(2).toInt(), Color.BLACK) }
        )).apply { setLayerInset(0, dp(3).toInt(), dp(3).toInt(), 0, 0); setLayerInset(1, 0, 0, dp(3).toInt(), dp(3).toInt()) }
        win.setPadding(0, 0, dp(3).toInt(), dp(3).toInt())
        val lp = android.widget.FrameLayout.LayoutParams(dp(460).toInt(), (root.height * 0.82f).toInt())
        lp.gravity = Gravity.CENTER; win.layoutParams = lp

        win.addView(TitleBar(act, "Settings") { hide() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28).toInt()))

        val scroll = ScrollView(act); scroll.isFillViewport = true
        val col = LinearLayout(act); col.orientation = LinearLayout.VERTICAL; col.setPadding(dp(16).toInt(), dp(12).toInt(), dp(16).toInt(), dp(16).toInt())

        col.addView(header("Appearance"))
        if (themes.isNotEmpty())
            col.addView(segmentRow("Theme", themes.map { it.second }, themes.map { it.first }, getTheme()) { setTheme(it) })
        col.addView(segmentRow("Night mode", listOf("System", "On", "Off"), listOf("system", "on", "off"), getNight()) { setNight(it) })
        col.addView(header("Home"))
        col.addView(toggleRow("Show app names", getLabels()) { setLabels(it) })
        col.addView(actionRow("Hidden apps (${hiddenCount()})", false) { onHiddenApps(); hide() })
        col.addView(header("Notifications"))
        col.addView(toggleRow("Show notification badges", getBadgesOn()) { setBadgesOn(it) })
        col.addView(actionRow("Grant notification access", false) { onBadges() })
        col.addView(header("Layout"))
        col.addView(actionRow("Reset home layout", false) { onResetHome(); hide() })
        col.addView(header("Data"))
        col.addView(actionRow("Back up layout", false) { onBackup() })
        col.addView(actionRow("Restore layout", false) { onRestore(); hide() })
        col.addView(header("About"))
        col.addView(infoRow("Board", "v$version"))

        scroll.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        win.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        scrim.addView(win)
        root.addView(scrim, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
    }

    fun hide() { overlay?.let { root.removeView(it) }; overlay = null }

    private fun tv(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(act).apply {
        this.text = text; typeface = if (bold) Typeface.create(chicago, Typeface.BOLD) else chicago
        textSize = size; setTextColor(color)
    }

    private fun header(t: String) = tv(t, 11f, BoardTheme.lo, true).apply {
        setPadding(0, dp(14).toInt(), 0, dp(6).toInt()); letterSpacing = 0.08f; text = t.uppercase()
    }

    private fun rowBase(): LinearLayout = LinearLayout(act).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12).toInt(), dp(12).toInt(), dp(12).toInt(), dp(12).toInt())
        background = android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dp(2).toInt(), Color.BLACK) }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6).toInt() }
    }

    private fun toggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit): View {
        val row = rowBase(); var on = value
        row.addView(tv(label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val chk = tv(if (on) "■" else "□", 18f, BoardTheme.ink) // filled/empty square
        row.addView(chk)
        row.setOnClickListener { on = !on; chk.text = if (on) "■" else "□"; onChange(on) }
        return row
    }

    private fun segmentRow(label: String, names: List<String>, values: List<String>, current: String, onChange: (String) -> Unit): View {
        val wrap = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        wrap.addView(rowBase().apply { addView(tv(label, 15f, BoardTheme.ink)) })
        val seg = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 0, 0, dp(6).toInt()) }
        names.forEachIndexed { i, n ->
            val sel = values[i] == current
            val b = tv(n, 14f, if (sel) BoardTheme.paper else BoardTheme.ink).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8).toInt(), dp(8).toInt(), dp(8).toInt(), dp(8).toInt())
                background = android.graphics.drawable.GradientDrawable().apply { setColor(if (sel) BoardTheme.ink else BoardTheme.field); setStroke(dp(2).toInt(), Color.BLACK) }
                setOnClickListener { onChange(values[i]); show() } // rebuild to reflect selection
            }
            seg.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = dp(6).toInt() })
        }
        wrap.addView(seg)
        return wrap
    }

    private fun actionRow(label: String, danger: Boolean, onClick: () -> Unit): View {
        val row = rowBase()
        row.addView(tv(label, 15f, if (danger) BoardTheme.rubric else BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(tv("›", 20f, BoardTheme.lo))
        row.setOnClickListener { onClick() }
        return row
    }

    private fun infoRow(label: String, value: String): View {
        val row = rowBase()
        row.addView(tv(label, 15f, BoardTheme.ink), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(tv(value, 14f, BoardTheme.lo))
        return row
    }

    @SuppressLint("ViewConstructor")
    inner class TitleBar(ctx: android.content.Context, val title: String, val onClose: () -> Unit) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = chicago; textAlign = Paint.Align.CENTER; color = BoardTheme.ink }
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

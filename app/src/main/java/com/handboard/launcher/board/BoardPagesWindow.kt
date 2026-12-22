package com.handboard.launcher.board

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** The Pages window: every home page as a row, with move, default, delete (empty pages, with Undo) and Add page. */
class BoardPagesWindow(private val act: Activity, private val root: FrameLayout) {
    /** One page as the window shows it. */
    class Page(val apps: Int, val isDefault: Boolean, val canDelete: Boolean)

    /** What the window asks its owner for. Every change is saved by the owner before the rows are read again. */
    interface Owner {
        fun pages(): List<Page>
        fun addPage()
        fun move(from: Int, to: Int)
        fun setDefault(index: Int)
        fun delete(index: Int)
        fun undoDelete()
    }

    private val d = act.resources.displayMetrics.density
    private fun dpi(v: Number) = (v.toFloat() * d).toInt()
    private val font = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private var overlay: View? = null
    val isOpen get() = overlay != null

    fun hide() { overlay?.let { root.removeView(it) }; overlay = null }

    fun open(owner: Owner) {
        hide()
        val scrim = FrameLayout(act).apply { setBackgroundColor(BoardTheme.scrim); setOnClickListener { hide() } }
        val win = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; background = BoardKitArt.window(d) ?: plain(BoardTheme.paper, 3); setOnClickListener {}
            setPadding(dpi(14), dpi(10), dpi(17), dpi(15)); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(text("Home pages", 17f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(button("Close") { hide() })
        win.addView(head)
        val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        win.addView(ScrollView(act).apply { addView(list) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val foot = FlowRow()
        win.addView(foot, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        var undo = false
        fun fill() {
            list.removeAllViews(); foot.removeAllViews()
            val pages = owner.pages()
            pages.forEachIndexed { i, p ->
                val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = BoardKitArt.window(d, room = 2f) ?: plain(BoardTheme.paper, 2); setPadding(dpi(12), dpi(8), dpi(10), dpi(8)) }
                val count = when (p.apps) { 0 -> "empty"; 1 -> "1 tile"; else -> "${p.apps} tiles" }
                card.addView(text(BoardPageLayout.rowLabel(i) + " · " + count + if (p.isDefault) " · default" else "", 15f))
                val row = FlowRow()
                if (i > 0) row.addView(button("Move up") { undo = false; owner.move(i, i - 1); fill() })
                if (i < pages.size - 1) row.addView(button("Move down") { undo = false; owner.move(i, i + 1); fill() })
                if (!p.isDefault) row.addView(button("Set as default") { owner.setDefault(i); fill() })
                if (p.canDelete) row.addView(button("Delete") { owner.delete(i); undo = true; fill() })
                if (row.childCount > 0) card.addView(row)
                list.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(8) })
            }
            foot.addView(button("Add page", true) { undo = false; owner.addPage(); fill() })
            if (undo) foot.addView(button("Undo") { undo = false; owner.undoDelete(); fill() })
        }
        fill()
        val w = minOf(root.width - dpi(24), dpi(520)); val h = minOf((root.height * 0.82f).toInt(), dpi(720))
        scrim.addView(win, FrameLayout.LayoutParams(w, h).apply { gravity = Gravity.CENTER })
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
    }

    private fun plain(face: Int, shadow: Int): Drawable = LayerDrawable(arrayOf(
        GradientDrawable().apply { setColor(Color.BLACK) },
        GradientDrawable().apply { setColor(face); setStroke(dpi(2), Color.BLACK) }
    )).apply { setLayerInset(0, dpi(shadow), dpi(shadow), 0, 0); setLayerInset(1, 0, 0, dpi(shadow), dpi(shadow)) }

    private fun text(s: String, size: Float) = TextView(act).apply { text = s; typeface = font; textSize = size; setTextColor(BoardTheme.ink) }

    private fun button(label: String, strong: Boolean = false, onClick: () -> Unit) = text(label, 14f).apply {
        gravity = Gravity.CENTER; contentDescription = label
        minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); minimumWidth = dpi(BoardA11yTargets.MIN_TARGET_DP)
        setPadding(dpi(12), dpi(6), dpi(12), dpi(6))
        setTextColor(BoardKitArt.buttonInk(strong) ?: if (strong) BoardTheme.paper else BoardTheme.ink)
        background = BoardKitArt.button(d, strong) ?: GradientDrawable().apply { setColor(if (strong) BoardTheme.ink else BoardTheme.case); setStroke(dpi(2), Color.BLACK) }
        setOnClickListener { onClick() }
    }

    /** Buttons side by side, wrapped to the next line when large text needs the room. */
    private inner class FlowRow : ViewGroup(act) {
        private val gap = dpi(8)
        override fun onMeasure(ws: Int, hs: Int) {
            val w = MeasureSpec.getSize(ws); var x = 0; var y = gap; var line = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i); c.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED)
                if (x > 0 && x + c.measuredWidth > w) { x = 0; y += line + gap; line = 0 }
                x += c.measuredWidth + gap; line = maxOf(line, c.measuredHeight)
            }
            setMeasuredDimension(w, y + line)
        }
        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            var x = 0; var y = gap; var line = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i)
                if (x > 0 && x + c.measuredWidth > r - l) { x = 0; y += line + gap; line = 0 }
                c.layout(x, y, x + c.measuredWidth, y + c.measuredHeight); x += c.measuredWidth + gap; line = maxOf(line, c.measuredHeight)
            }
        }
    }
}

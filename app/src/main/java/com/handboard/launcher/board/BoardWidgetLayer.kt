package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Outline
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewGroup
import android.widget.FrameLayout
import com.handboard.launcher.board.BoardTheme
import com.handboard.launcher.board.BoardWidgetLook
import kotlin.math.abs
import kotlin.math.roundToInt

/** A widget on the home, among the apps. */
class WidgetItem(val id: Int, override val label: String, var size: BoardFlow.Size) : BoardItem()

/**
 * The real widgets, over the home that draws the tiles. The home says with every frame where each widget is ([put], then [done]), so widgets
 * move with the pages, make room and glide like any tile. A finger on a widget is also shown to the home, which takes over when it is a
 * swipe or a long press.
 */
@SuppressLint("ViewConstructor")
class BoardWidgetLayer(ctx: Context, private val home: BoardLauncherView, private val awm: AppWidgetManager, private val host: AppWidgetHost) : FrameLayout(ctx) {
    private val d = resources.displayMetrics.density
    private val frames = HashMap<Int, Frame>()
    private val want = HashMap<Int, RectF>()
    private var liftedId = -1
    private var pending = false
    var look: BoardWidgetLook.Look = BoardWidgetLook.Look()
        set(value) {
            field = value
            frames.values.forEach { it.style() }
        }

    init { clipChildren = false }

    fun put(id: Int, x: Float, y: Float, w: Float, h: Float, lifted: Boolean = false) {
        want.getOrPut(id) { RectF() }.set(x, y, x + w, y + h)
        frames[id]?.let { it.translationX = x; it.translationY = y }
        if (lifted) liftedId = id
    }

    /** After a frame of the home: new widgets are made, sizes set, and widgets of other pages hidden. Views cannot be changed while drawing. */
    fun done() {
        val lift = liftedId; liftedId = -1
        val same = frames.all { (id, f) ->
            val r = want[id]; (f.visibility == VISIBLE) == (r != null) && f.isLifted == (id == lift) && (r == null || f.fits(r))
        } && want.keys.all { it in frames }
        if (same) { want.clear(); return }
        if (pending) return
        pending = true
        val now = want.mapValues { RectF(it.value) }; want.clear()
        post { pending = false; apply(now, lift) }
    }

    private fun apply(now: Map<Int, RectF>, lift: Int) {
        for ((id, r) in now) {
            val f = frames[id] ?: make(id)?.also { frames[id] = it } ?: continue
            f.setSize(r); f.translationX = r.left; f.translationY = r.top
        }
        for ((id, f) in frames) {
            f.visibility = if (id in now) VISIBLE else INVISIBLE
            if (f.isLifted != (id == lift)) { f.isLifted = id == lift; val s = if (f.isLifted) 1.04f else 1f; f.animate().scaleX(s).scaleY(s).setDuration(120).start(); if (f.isLifted) f.bringToFront() }
        }
        home.invalidate()
    }

    /** Forgets widgets that are not on the home any more. */
    fun keepOnly(ids: Set<Int>) { (frames.keys - ids).forEach { id -> frames.remove(id)?.let { removeView(it) } } }

    private fun make(id: Int): Frame? {
        val info = awm.getAppWidgetInfo(id) ?: return null
        val v = runCatching { host.createView(context, id, info) }.getOrNull() ?: return null
        v.setPadding(0, 0, 0, 0)
        return Frame(id, v).also { addView(it, LayoutParams(1, 1)) }
    }

    /** One widget and the finger on it. */
    private inner class Frame(private val id: Int, private val widget: AppWidgetHostView) : FrameLayout(context) {
        var isLifted = false
        private var homeHasIt = false; private var watching = false
        private var x0 = 0f; private var y0 = 0f
        private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
        init { addView(widget, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)); importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO; style() }

        fun style() {
            val p = BoardWidgetLook.paddingPx(look.padding, d).toInt()
            setPadding(p, p, p, p)
            if (look.round) {
                widget.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, BoardWidgetLook.radiusPx(look.radiusDp, d))
                    }
                }
                widget.clipToOutline = true
            } else {
                widget.clipToOutline = false
            }
            if (look.frame) {
                val gd = GradientDrawable()
                gd.setColor(android.graphics.Color.TRANSPARENT)
                gd.setStroke((2 * d).toFloat().toInt(), android.graphics.Color.BLACK)
                if (look.round) gd.cornerRadius = BoardWidgetLook.radiusPx(look.radiusDp, d)
                widget.foreground = gd
            } else {
                widget.foreground = null
            }
            widget.invalidateOutline()
        }

        fun fits(r: RectF) = layoutParams.width == r.width().roundToInt() && layoutParams.height == r.height().roundToInt()
        fun setSize(r: RectF) {
            if (fits(r)) return
            layoutParams = layoutParams.apply { width = r.width().roundToInt(); height = r.height().roundToInt() }
            val w = (r.width() / d).roundToInt(); val h = (r.height() / d).roundToInt()
            @Suppress("DEPRECATION") widget.updateAppWidgetSize(null, w, h, w, h)
        }

        private fun toHome(e: MotionEvent, action: Int = e.actionMasked) {
            val at = IntArray(2); home.getLocationOnScreen(at)
            val c = MotionEvent.obtain(e.downTime, e.eventTime, action, e.rawX - at[0], e.rawY - at[1], 0)
            home.onTouchEvent(c); c.recycle()
        }
        private fun cancelWidget(e: MotionEvent) { val c = MotionEvent.obtain(e); c.action = MotionEvent.ACTION_CANCEL; super.dispatchTouchEvent(c); c.recycle() }

        /** A list inside the widget keeps its up and down movement. */
        private fun scrolls(v: View): Boolean = v.canScrollVertically(1) || v.canScrollVertically(-1) || v is ViewGroup && (0 until v.childCount).any { scrolls(v.getChildAt(it)) }

        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    x0 = e.rawX; y0 = e.rawY; watching = true
                    toHome(e); homeHasIt = home.edit.isActive || home.hasFinger
                    if (!homeHasIt) super.dispatchTouchEvent(e)
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN -> if (!homeHasIt && watching) { watching = false; toHome(e, MotionEvent.ACTION_CANCEL) }
            }
            if (homeHasIt) { if (e.actionMasked == MotionEvent.ACTION_MOVE || e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) toHome(e); return true }
            if (watching) {
                val dx = abs(e.rawX - x0); val dy = abs(e.rawY - y0)
                if (dy > dx && dy > slop / 2 && !home.hasFinger && scrolls(widget)) { watching = false; toHome(e, MotionEvent.ACTION_CANCEL) }
                else if (home.hasFinger || e.actionMasked == MotionEvent.ACTION_MOVE) {
                    toHome(e)
                    if (home.hasFinger) { homeHasIt = true; cancelWidget(e); return true }
                } else { watching = false; toHome(e, MotionEvent.ACTION_CANCEL) }          // a tap belongs to the widget
            }
            super.dispatchTouchEvent(e)
            return true
        }
        /** Frame only relays finger events to the home and to the widget inside: a tap belongs to the
         *  widget, and Frame itself is hidden from accessibility (importantForAccessibility = NO), so
         *  there is nothing for performClick to do here. */
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent) = true
    }
}

package com.handboard.launcher.board

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** A widget that was held: a frame with a handle that changes its size while the finger moves, and what else can be done with it. */
class BoardWidgetBox(private val act: Activity, private val root: FrameLayout, private val home: BoardLauncherView) {
    private val d = act.resources.displayMetrics.density
    private fun dpi(v: Number) = (v.toFloat() * d).toInt()
    private val font = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private var overlay: View? = null
    private var onClosed: () -> Unit = {}
    val isOpen get() = overlay != null

    fun hide() { val o = overlay ?: return; home.stretch = null; overlay = null; root.removeView(o); onClosed() }

    fun show(item: WidgetItem, onRemove: () -> Unit, onClosed: () -> Unit) {
        hide(); this.onClosed = onClosed
        val box = Box(item)
        val bar = android.widget.LinearLayout(act)
        bar.addView(button("Remove", false) { hide(); onRemove() })
        bar.addView(button("Done", true) { hide() }, android.widget.LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dpi(8) })
        val scrim = FrameLayout(act)
        scrim.addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // the handle can be switched off (Settings, Widgets); a screen reader always gets it
        val reader = (act.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager)?.isTouchExplorationEnabled == true
        box.handles = BoardWidgetRules.showsHandles(home.widgetRules, reader)
        if (box.handles) scrim.addView(box.handle, FrameLayout.LayoutParams(dpi(48), dpi(48)))
        scrim.addView(bar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = home.dockGap() + dpi(8) })
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
    }

    private fun button(s: String, strong: Boolean, onClick: () -> Unit) = TextView(act).apply {
        text = s; typeface = font; textSize = 14f; gravity = Gravity.CENTER; minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); setPadding(dpi(18), dpi(6), dpi(18), dpi(6))
        setTextColor(BoardKitArt.buttonInk(strong) ?: if (strong) BoardTheme.paper else BoardTheme.ink)
        background = BoardKitArt.button(d, strong) ?: GradientDrawable().apply { setColor(if (strong) BoardTheme.ink else BoardTheme.case); setStroke(dpi(2), Color.BLACK) }
        setOnClickListener { onClick() }
    }

    @SuppressLint("ViewConstructor")
    private inner class Box(private val item: WidgetItem) : View(act) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val at = RectF()
        private val r = RectF()
        val handle = Handle()
        var handles = true
        private var pulling = false; private var fx = 0f; private var fy = 0f
        init { home.startResize() }

        private fun resize(w: Int, h: Int) { if (home.resize(item, BoardFlow.Size(w, h))) { performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); handle.say() }; invalidate() }

        override fun onDraw(c: Canvas) {
            if (!home.widgetRect(item, at)) { post { hide() }; return }
            // while the handle is pulled the frame goes with the finger, and the widget behind it takes the nearest size
            r.set(at); if (pulling) { r.right = maxOf(minOf(fx, width - 8 * d), r.left + 30 * d); r.bottom = maxOf(minOf(fy, height - home.dockGap() - 10 * d), r.top + 30 * d) }
            p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.color = BoardTheme.rubric
            c.drawRoundRect(r.left - 3 * d, r.top - 3 * d, r.right + 3 * d, r.bottom + 3 * d, 8 * d, 8 * d, p)
            if (handles) {
                p.style = Paint.Style.FILL; p.color = BoardTheme.paper; c.drawCircle(r.right, r.bottom, 11 * d, p)
                p.style = Paint.Style.STROKE; p.color = BoardTheme.rubric; c.drawCircle(r.right, r.bottom, 11 * d, p)
            }
            handle.translationX = (r.right - 24 * d).coerceAtMost(width - 48 * d); handle.translationY = r.bottom - 24 * d
            postInvalidateOnAnimation()
        }
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP) hide()               // a tap anywhere else is the end of it
            return true
        }

        inner class Handle : View(act) {
            init { say(); isFocusable = true }
            fun say() { contentDescription = "Size ${item.size.w} by ${item.size.h}, drag to change" }
            @SuppressLint("ClickableViewAccessibility")
            override fun onTouchEvent(e: MotionEvent): Boolean {
                val o = IntArray(2); this@Box.getLocationOnScreen(o); val x = e.rawX - o[0]; val y = e.rawY - o[1]
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        pulling = true; fx = x; fy = y
                        if (!home.widgetRules.snap) home.stretch = Triple(item.id, x - at.left, y - at.top)
                        home.sizeAt(x - at.left, y - at.top).let { resize(it.w, it.h) } }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { pulling = false; home.stretch = null; this@Box.invalidate() }
                }
                return true
            }
            override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(info)
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(1, "Wider")); info.addAction(AccessibilityNodeInfo.AccessibilityAction(2, "Narrower"))
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(3, "Taller")); info.addAction(AccessibilityNodeInfo.AccessibilityAction(4, "Shorter"))
            }
            override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
                val s = item.size
                when (action) { 1 -> resize(s.w + 1, s.h); 2 -> resize(s.w - 1, s.h); 3 -> resize(s.w, s.h + 1); 4 -> resize(s.w, s.h - 1); else -> return super.performAccessibilityAction(action, arguments) }
                return true
            }
        }
    }
}

package com.handboard.launcher.board

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Size, place and spoken label of the undo bar, in dp. No Android types. */
object BoardUndoPlace {
    const val MIN_TARGET_DP = 48f
    const val MAX_WIDTH_DP = 420f
    const val MARGIN_DP = 16f
    const val LABEL = "Folder, 1 app, double-tap to expand"

    fun width(leafWidth: Float): Float = minOf(leafWidth - 2 * MARGIN_DP, MAX_WIDTH_DP).coerceAtLeast(MIN_TARGET_DP)
    fun left(leafLeft: Float, leafRight: Float, width: Float): Float = leafLeft + (leafRight - leafLeft - width) / 2f
    fun height(textHeight: Float): Float = maxOf(MIN_TARGET_DP, textHeight + 24f)
}

/** A short message with an Undo button, shown above the dock. */
class BoardUndoBar(context: Context) : LinearLayout(context) {
    private val message = TextView(context)
    private val action = Button(context)
    private var shownAt = 0L
    private var windowMs = 0L
    private var onUndo: (() -> Unit)? = null
    private val hide = Runnable { close() }

    /** True only while the bar is visible and Undo is still allowed. */
    val isOpen: Boolean
        get() = visibility == View.VISIBLE &&
            BoardTidy.undoOpen(shownAt, SystemClock.uptimeMillis(), windowMs)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        contentDescription = BoardUndoPlace.LABEL
        setPadding(dp(16), dp(4), dp(4), dp(4))
        message.textSize = 14f
        message.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        addView(message, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        action.textSize = 14f
        action.isAllCaps = false
        action.minHeight = dp(48)
        action.minimumHeight = dp(48)
        action.minWidth = dp(64)
        action.minimumWidth = dp(64)
        action.stateListAnimator = null
        action.setBackgroundColor(Color.TRANSPARENT)
        action.setOnClickListener {
            if (isOpen) {
                val run = onUndo
                close()
                run?.invoke()
            }
        }
        addView(action, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    /** Shows the bar; a bar that is already open is replaced. */
    fun show(text: String, undoLabel: String, back: Int, bottomGap: Int, undo: () -> Unit) {
        removeCallbacks(hide)
        val solid = back or 0xFF000000.toInt()
        val ink = BoardTidy.inkOn(solid)
        setBackgroundColor(solid)
        message.setTextColor(ink)
        action.setTextColor(ink)
        action.text = undoLabel
        onUndo = undo
        (layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            it.bottomMargin = bottomGap + dp(16)
            layoutParams = it
        }
        windowMs = timeout()
        shownAt = SystemClock.uptimeMillis()
        visibility = View.VISIBLE
        message.text = text
        bringToFront()
        postDelayed(hide, windowMs)
    }

    /** Hides the bar and ends the offer. */
    fun close() {
        removeCallbacks(hide)
        onUndo = null
        visibility = View.GONE
    }

    private fun timeout(): Long {
        if (Build.VERSION.SDK_INT < 29) return BoardTidy.UNDO_MS
        val manager = context.getSystemService(AccessibilityManager::class.java)
            ?: return BoardTidy.UNDO_MS
        return manager.getRecommendedTimeoutMillis(
            BoardTidy.UNDO_MS.toInt(),
            AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS
        ).toLong()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val windowDp = (MeasureSpec.getSize(widthMeasureSpec) / resources.displayMetrics.density).toInt()
        val width = dp(BoardTidy.barWidthDp(windowDp))
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

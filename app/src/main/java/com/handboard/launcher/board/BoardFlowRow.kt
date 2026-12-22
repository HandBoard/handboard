package com.handboard.launcher.board

import android.content.Context
import android.view.ViewGroup

/** Views side by side, wrapped to the next line when large text or a small screen needs the room. */
class BoardFlowRow(ctx: Context) : ViewGroup(ctx) {
    private val gap = (8 * ctx.resources.displayMetrics.density).toInt()

    /** Places the children for a width; returns the height they need. */
    private fun place(width: Int, put: Boolean): Int {
        val right = width - paddingRight; var x = paddingLeft; var y = paddingTop + gap; var line = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (x > paddingLeft && x + c.measuredWidth > right) { x = paddingLeft; y += line + gap; line = 0 }
            if (put) c.layout(x, y, x + c.measuredWidth, y + c.measuredHeight)
            x += c.measuredWidth + gap; line = maxOf(line, c.measuredHeight)
        }
        return y + line + paddingBottom
    }

    override fun onMeasure(ws: Int, hs: Int) {
        val w = MeasureSpec.getSize(ws)
        for (i in 0 until childCount) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(maxOf(0, w - paddingLeft - paddingRight), MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED)
        setMeasuredDimension(w, place(w, false))
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) { place(r - l, true) }
}

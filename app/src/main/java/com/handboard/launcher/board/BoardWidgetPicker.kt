package com.handboard.launcher.board

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** The Widgets window: every widget of the installed apps with its picture and size. A tap puts it on the page that is shown. */
class BoardWidgetPicker(private val act: Activity, private val root: FrameLayout, private val awm: AppWidgetManager) {
    private val d = act.resources.displayMetrics.density
    private fun dpi(v: Number) = (v.toFloat() * d).toInt()
    private val font = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)
    private val loader = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var overlay: View? = null
    val isOpen get() = overlay != null

    fun hide() { overlay?.let { root.removeView(it) }; overlay = null }

    fun show(sizeOf: (AppWidgetProviderInfo) -> BoardFlow.Size, onPick: (AppWidgetProviderInfo) -> Unit) {
        hide()
        val scrim = FrameLayout(act).apply { setBackgroundColor(BoardTheme.scrim); setOnClickListener { hide() } }
        val win = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dpi(14), dpi(12), dpi(17), dpi(15)); setOnClickListener {}
            background = BoardKitArt.window(d) ?: GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dpi(2), Color.BLACK) }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        win.addView(text("Widgets", 17f))
        val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val pm = act.packageManager
        val apps = runCatching { awm.installedProviders }.getOrDefault(emptyList())
            .groupBy { i -> runCatching { pm.getApplicationLabel(pm.getApplicationInfo(i.provider.packageName, 0)).toString() }.getOrDefault(i.provider.packageName) }
        for ((app, infos) in apps.toSortedMap(String.CASE_INSENSITIVE_ORDER)) {
            list.addView(text(app, 13f).apply { setPadding(dpi(2), dpi(14), 0, dpi(4)) })
            for (i in infos) list.addView(row(i, sizeOf(i)) { hide(); onPick(i) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dpi(6) })
        }
        if (apps.isEmpty()) list.addView(text("No app on this device has a widget.", 14f).apply { setPadding(0, dpi(24), 0, dpi(24)) })
        win.addView(ScrollView(act).apply { addView(list) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        win.addView(text("Cancel", 14f).apply {
            gravity = Gravity.CENTER; minimumHeight = dpi(BoardA11yTargets.MIN_TARGET_DP); setTextColor(BoardKitArt.buttonInk(false) ?: BoardTheme.ink)
            background = BoardKitArt.button(d, false) ?: GradientDrawable().apply { setColor(BoardTheme.case); setStroke(dpi(2), Color.BLACK) }
            setOnClickListener { hide() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(8) })
        scrim.addView(win, FrameLayout.LayoutParams(minOf(root.width - dpi(24), dpi(560)), minOf((root.height * .84f).toInt(), dpi(720))).apply { gravity = Gravity.CENTER })
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = scrim
    }

    private fun text(s: String, size: Float) = TextView(act).apply { text = s; typeface = font; textSize = size; setTextColor(BoardTheme.ink) }

    private fun row(info: AppWidgetProviderInfo, size: BoardFlow.Size, onClick: () -> Unit): View {
        val name = info.loadLabel(act.packageManager) ?: "Widget"
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(8), dpi(8), dpi(12), dpi(8)); minimumHeight = dpi(80)
            background = BoardKitArt.button(d, false) ?: GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dpi(1.5f), Color.BLACK) }
            contentDescription = "$name, ${size.w} by ${size.h}"; isFocusable = true
            setOnClickListener { onClick() }
        }
        val pic = ImageView(act).apply { scaleType = ImageView.ScaleType.FIT_CENTER; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        row.addView(pic, LinearLayout.LayoutParams(dpi(112), dpi(72)).apply { marginEnd = dpi(12) })
        val words = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS }
        words.addView(text(name, 15f)); words.addView(text("${size.w} × ${size.h}", 12f))
        row.addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val w = dpi(112); val h = dpi(72)
        loader.execute {
            val img = runCatching { info.loadPreviewImage(act, 0) ?: info.loadIcon(act, 0) }.getOrNull() ?: return@execute
            val iw = maxOf(1, img.intrinsicWidth); val ih = maxOf(1, img.intrinsicHeight); val s = minOf(w / iw.toFloat(), h / ih.toFloat())
            val small = Bitmap.createBitmap(maxOf(1, (iw * s).toInt()), maxOf(1, (ih * s).toInt()), Bitmap.Config.ARGB_8888)
            runCatching { img.setBounds(0, 0, small.width, small.height); img.draw(Canvas(small)) }
            pic.post { pic.setImageBitmap(small) }
        }
        return row
    }
}

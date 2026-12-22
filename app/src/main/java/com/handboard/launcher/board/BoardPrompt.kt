package com.handboard.launcher.board

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** A small Board-styled text-input modal (rename app, rename folder, etc.). */
class BoardPrompt(private val act: Activity, private val root: FrameLayout) {
    private val d = act.resources.displayMetrics.density
    private fun dp(v: Number) = (v.toFloat() * d).toInt()
    private val uiFont = runCatching { Typeface.createFromAsset(act.assets, BoardThemes.fontAsset()) }.getOrDefault(Typeface.MONOSPACE)

    fun show(title: String, initial: String, onOk: (String) -> Unit) {
        val scrim = FrameLayout(act); scrim.setBackgroundColor(BoardTheme.scrim); scrim.setOnClickListener { root.removeView(scrim) }
        val win = LinearLayout(act); win.orientation = LinearLayout.VERTICAL; win.setOnClickListener {}
        win.background = BoardKitArt.window(d) ?: android.graphics.drawable.LayerDrawable(arrayOf(
            android.graphics.drawable.GradientDrawable().apply { setColor(Color.BLACK) },
            android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.paper); setStroke(dp(2), Color.BLACK) }
        )).apply { setLayerInset(0, dp(3), dp(3), 0, 0); setLayerInset(1, 0, 0, dp(3), dp(3)) }
        win.setPadding(dp(16), dp(14), dp(16) + dp(3), dp(14) + dp(3))
        val lp = FrameLayout.LayoutParams(dp(360), ViewGroup.LayoutParams.WRAP_CONTENT); lp.gravity = Gravity.CENTER; win.layoutParams = lp

        win.addView(TextView(act).apply { text = title; typeface = uiFont; textSize = 13f; setTextColor(BoardTheme.lo); setPadding(0, 0, 0, dp(8)) })
        val field = EditText(act).apply {
            setText(initial); setSelection(initial.length); typeface = uiFont; textSize = 16f; setTextColor(BoardTheme.ink); isSingleLine = true
            background = android.graphics.drawable.GradientDrawable().apply { setColor(BoardTheme.field); setStroke(dp(2), Color.BLACK) }
            setPadding(dp(10), dp(8), dp(10), dp(8)); minHeight = dp(BoardA11yTargets.MIN_TARGET_DP)
        }
        win.addView(field, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val btns = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(12), 0, 0); gravity = Gravity.END }
        fun btn(label: String, strong: Boolean, onClick: () -> Unit) = TextView(act).apply {
            text = label; typeface = uiFont; textSize = 14f
            setTextColor(BoardKitArt.buttonInk(strong) ?: if (strong) BoardTheme.paper else BoardTheme.ink); gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8)); minHeight = dp(BoardA11yTargets.MIN_TARGET_DP); minWidth = dp(BoardA11yTargets.MIN_TARGET_DP)
            background = BoardKitArt.button(d, strong) ?: android.graphics.drawable.GradientDrawable().apply { setColor(if (strong) BoardTheme.ink else BoardTheme.case); setStroke(dp(2), Color.BLACK) }
            setOnClickListener { onClick() }
        }
        btns.addView(btn("Cancel", false) { root.removeView(scrim) })
        btns.addView(btn("OK", true) { onOk(field.text.toString().trim()); root.removeView(scrim) }.also { (it.layoutParams as? LinearLayout.LayoutParams) })
        (btns.getChildAt(1).layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart = dp(8)
        win.addView(btns, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // the window stays above the keyboard, and the keyboard's own check key means OK
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scrim) { v, insets ->
            v.setPadding(0, 0, 0, insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom); insets
        }
        field.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        field.setOnEditorActionListener { _, id, _ ->
            if (id == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { onOk(field.text.toString().trim()); root.removeView(scrim); true } else false
        }
        scrim.addView(win)
        root.addView(scrim, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        field.requestFocus()
        androidx.core.view.ViewCompat.requestApplyInsets(scrim)
    }
}

package com.handboard.launcher.board

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object BoardWidgetRules {
    const val SNAP_KEY = "set:wSnap"
    const val HANDLES_KEY = "set:wHandles"
    const val SETUP_KEY = "set:wAsk"
    const val HANDLE_LABEL = "Resize handle"

    data class Rules(val snap: Boolean = true, val handles: Boolean = true, val setup: Boolean = true)

    fun flag(saved: Any?, fallback: Boolean): Boolean {
        if (saved is Boolean) return saved
        if (saved is String) {
            val lower = saved.trim().lowercase()
            if (lower == "true") return true
            if (lower == "false") return false
        }
        return fallback
    }

    fun rules(all: Map<String, *>): Rules {
        return Rules(
            snap = flag(all[SNAP_KEY], true),
            handles = flag(all[HANDLES_KEY], true),
            setup = flag(all[SETUP_KEY], true)
        )
    }

    fun isDefault(rules: Rules): Boolean = rules == Rules()

    fun showsHandles(rules: Rules, touchExploration: Boolean): Boolean = rules.handles || touchExploration

    fun cells(px: Float, pitch: Float, tile: Float, max: Int): Int {
        if (pitch <= 0) return 1
        val m = maxOf(1, max)
        val free = px.coerceIn(tile, tile + (m - 1) * pitch)
        return ((free - tile) / pitch).roundToInt() + 1
    }

    fun span(px: Float, pitch: Float, tile: Float, max: Int, snap: Boolean): Float {
        if (pitch <= 0) return tile
        return if (snap) {
            tile + (cells(px, pitch, tile, max) - 1) * pitch
        } else {
            px.coerceIn(tile, tile + (maxOf(1, max) - 1) * pitch)
        }
    }

    fun opensSetup(rules: Rules, hasSetup: Boolean, optional: Boolean): Boolean = hasSetup && (rules.setup || !optional)
}

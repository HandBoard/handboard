package com.handboard.launcher.board

import android.content.SharedPreferences

/**
 * The theme engine. A Theme is the full set of visual tokens (colours day/night, wallpaper tones,
 * font, corner style, icon style). retro-bitmap is theme #1; more built-ins + user-created themes layer on.
 */
object BoardThemes {

    /** day/night colour pair helper. */
    private fun c(day: Long, night: Long) = intArrayOf(day.toInt(), night.toInt())
    private fun rgb(r: Int, g: Int, b: Int) = intArrayOf(r, g, b)

    class Def(
        val id: String,
        val name: String,
        val paper: IntArray, val case: IntArray, val ink: IntArray, val hi: IntArray, val lo: IntArray,
        val halo: IntArray, val rubric: IntArray, val field: IntArray, val scrim: IntArray, // each [day, night]
        val railFill: Int, val railHi: Int, val railLo: Int, val railInk: Int,
        val wallDay: Array<IntArray>, val wallNight: Array<IntArray>, // [dark, base, light], each [r,g,b]
        val font: String = "jersey25.ttf",
        val googleFont: String? = null,   // overrides [font] with a Downloadable (Google) font family
        val cornerStep: Boolean = true,   // stepped corners vs rounded
        val iconStyle: String = "bitmap"  // bitmap | rounded | squircle | masked
    )

    val MAC = Def(
        "classic", "Classic",
        paper = c(0xFFF8F4E4, 0xFF2A261C), case = c(0xFFDAD2B4, 0xFF3A3626), ink = c(0xFF1C1A14, 0xFFEFE6C8),
        hi = c(0xFFF3EEDB, 0xFF58503A), lo = c(0xFF9B9274, 0xFF14120C), halo = c(0xFFF8F4E4, 0xFF14120C),
        rubric = c(0xFFDD0806, 0xFFFF8A7A), field = c(0xFFFFFFFF, 0xFF14120C), scrim = c(0xC8142028, 0xC8000000),
        railFill = 0xFFDAD2B4.toInt(), railHi = 0xFFF3EEDB.toInt(), railLo = 0xFF9B9274.toInt(), railInk = 0xFF1C1A14.toInt(),
        wallDay = arrayOf(rgb(0x3F, 0x6F, 0x80), rgb(0x5E, 0x8C, 0x99), rgb(0x7F, 0xA9, 0xB5)),
        wallNight = arrayOf(rgb(0x22, 0x2F, 0x35), rgb(0x2E, 0x3F, 0x46), rgb(0x3A, 0x53, 0x5C))
    )

    val MIDNIGHT = Def(
        "midnight", "Midnight",
        paper = c(0xFF20242C, 0xFF171A20), case = c(0xFF2A2F38, 0xFF21252C), ink = c(0xFFE6EAF0, 0xFFE6EAF0),
        hi = c(0xFF3A414D, 0xFF323845), lo = c(0xFF10131A, 0xFF0B0D12), halo = c(0xFF10131A, 0xFF0B0D12),
        rubric = c(0xFFFF5C7A, 0xFFFF5C7A), field = c(0xFF12151B, 0xFF0E1015), scrim = c(0xC8060810, 0xD0040509),
        railFill = 0xFF2A2F38.toInt(), railHi = 0xFF3A414D.toInt(), railLo = 0xFF10131A.toInt(), railInk = 0xFFE6EAF0.toInt(),
        wallDay = arrayOf(rgb(0x1A, 0x22, 0x30), rgb(0x23, 0x2D, 0x40), rgb(0x2E, 0x3A, 0x52)),
        wallNight = arrayOf(rgb(0x12, 0x18, 0x24), rgb(0x1A, 0x22, 0x30), rgb(0x23, 0x2D, 0x40))
    )

    val PAPER = Def(
        "paper", "Paper",
        paper = c(0xFFFBFAF4, 0xFF2A2822), case = c(0xFFEDE8DA, 0xFF3A382E), ink = c(0xFF2A2620, 0xFFEFEADC),
        hi = c(0xFFFFFFFF, 0xFF4C4A3E), lo = c(0xFFB8B0A0, 0xFF16140E), halo = c(0xFFFBFAF4, 0xFF16140E),
        rubric = c(0xFFC0311A, 0xFFFF8A7A), field = c(0xFFFFFFFF, 0xFF16140E), scrim = c(0xB8302A20, 0xC8000000),
        railFill = 0xFFEDE8DA.toInt(), railHi = 0xFFFFFFFF.toInt(), railLo = 0xFFB8B0A0.toInt(), railInk = 0xFF2A2620.toInt(),
        wallDay = arrayOf(rgb(0xCB, 0xD4, 0xCC), rgb(0xDC, 0xE4, 0xDC), rgb(0xEC, 0xF1, 0xEC)),
        wallNight = arrayOf(rgb(0x22, 0x28, 0x24), rgb(0x2C, 0x33, 0x2E), rgb(0x3A, 0x43, 0x3C))
    )

    val builtIn = listOf(MAC, MIDNIGHT, PAPER)
    var active: Def = MAC
        private set

    /** Bundled fonts (all OFL, from Google Fonts): display name -> asset file. */
    val FONTS = listOf(
        "Jersey 25" to "jersey25.ttf",
        "Silkscreen" to "silk.ttf",
        "Pixelify Sans" to "pixelifysans.ttf",
        "Press Start 2P" to "pressstart2p.ttf",
        "VT323" to "vt323.ttf",
        "DotGothic16" to "dotgothic16.ttf",
    )
    /** A user font choice that overrides the theme's font app-wide (null = use the theme's font). */
    var fontOverride: String? = null
        private set
    fun fontAsset(): String = fontOverride ?: active.font

    fun load(prefs: SharedPreferences) {
        val id = prefs.getString("theme", "classic")
        active = builtIn.firstOrNull { it.id == id } ?: MAC
        fontOverride = prefs.getString("fontOverride", null)
    }
    fun select(id: String, prefs: SharedPreferences) {
        active = builtIn.firstOrNull { it.id == id } ?: MAC
        prefs.edit().putString("theme", active.id).apply()
    }
    fun selectFont(asset: String?, prefs: SharedPreferences) {
        fontOverride = asset
        prefs.edit().apply { if (asset == null) remove("fontOverride") else putString("fontOverride", asset) }.apply()
    }
}

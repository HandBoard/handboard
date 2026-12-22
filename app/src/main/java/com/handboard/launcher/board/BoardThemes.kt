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
        val undoToastFill: Int, val undoToastInk: Int, // undo toast panel and its text, AA contrast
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
        undoToastFill = 0xFFF8F4E4.toInt(), undoToastInk = 0xFF1C1A14.toInt(),
        wallDay = arrayOf(rgb(0x3F, 0x6F, 0x80), rgb(0x5E, 0x8C, 0x99), rgb(0x7F, 0xA9, 0xB5)),
        wallNight = arrayOf(rgb(0x22, 0x2F, 0x35), rgb(0x2E, 0x3F, 0x46), rgb(0x3A, 0x53, 0x5C))
    )

    val MIDNIGHT = Def(
        "midnight", "Midnight",
        paper = c(0xFF20242C, 0xFF171A20), case = c(0xFF2A2F38, 0xFF21252C), ink = c(0xFFE6EAF0, 0xFFE6EAF0),
        hi = c(0xFF3A414D, 0xFF323845), lo = c(0xFF10131A, 0xFF0B0D12), halo = c(0xFF10131A, 0xFF0B0D12),
        rubric = c(0xFFFF5C7A, 0xFFFF5C7A), field = c(0xFF12151B, 0xFF0E1015), scrim = c(0xC8060810, 0xD0040509),
        railFill = 0xFF2A2F38.toInt(), railHi = 0xFF3A414D.toInt(), railLo = 0xFF10131A.toInt(), railInk = 0xFFE6EAF0.toInt(),
        undoToastFill = 0xFF20242C.toInt(), undoToastInk = 0xFFE6EAF0.toInt(),
        wallDay = arrayOf(rgb(0x1A, 0x22, 0x30), rgb(0x23, 0x2D, 0x40), rgb(0x2E, 0x3A, 0x52)),
        wallNight = arrayOf(rgb(0x12, 0x18, 0x24), rgb(0x1A, 0x22, 0x30), rgb(0x23, 0x2D, 0x40))
    )

    val PAPER = Def(
        "paper", "Paper",
        paper = c(0xFFFBFAF4, 0xFF2A2822), case = c(0xFFEDE8DA, 0xFF3A382E), ink = c(0xFF2A2620, 0xFFEFEADC),
        hi = c(0xFFFFFFFF, 0xFF4C4A3E), lo = c(0xFFB8B0A0, 0xFF16140E), halo = c(0xFFFBFAF4, 0xFF16140E),
        rubric = c(0xFFC0311A, 0xFFFF8A7A), field = c(0xFFFFFFFF, 0xFF16140E), scrim = c(0xB8302A20, 0xC8000000),
        railFill = 0xFFEDE8DA.toInt(), railHi = 0xFFFFFFFF.toInt(), railLo = 0xFFB8B0A0.toInt(), railInk = 0xFF2A2620.toInt(),
        undoToastFill = 0xFFFBFAF4.toInt(), undoToastInk = 0xFF2A2620.toInt(),
        wallDay = arrayOf(rgb(0xCB, 0xD4, 0xCC), rgb(0xDC, 0xE4, 0xDC), rgb(0xEC, 0xF1, 0xEC)),
        wallNight = arrayOf(rgb(0x22, 0x28, 0x24), rgb(0x2C, 0x33, 0x2E), rgb(0x3A, 0x43, 0x3C))
    )

    val TERMINAL = Def(
        "terminal", "Terminal",
        paper = c(0xFF0B160B, 0xFF060D06), case = c(0xFF123012, 0xFF0C1E0C), ink = c(0xFF38F038, 0xFF38F038),
        hi = c(0xFF1C441C, 0xFF163616), lo = c(0xFF030703, 0xFF020402), halo = c(0xFF030703, 0xFF020402),
        rubric = c(0xFFF0E838, 0xFFF0E838), field = c(0xFF0E1E0E, 0xFF060D06), scrim = c(0xD2000800, 0xDC000400),
        railFill = 0xFF123012.toInt(), railHi = 0xFF1C441C.toInt(), railLo = 0xFF030703.toInt(), railInk = 0xFF38F038.toInt(),
        undoToastFill = 0xFF0B160B.toInt(), undoToastInk = 0xFF38F038.toInt(),
        wallDay = arrayOf(rgb(0x05, 0x14, 0x05), rgb(0x0A, 0x22, 0x0A), rgb(0x10, 0x30, 0x10)),
        wallNight = arrayOf(rgb(0x03, 0x0C, 0x03), rgb(0x06, 0x16, 0x06), rgb(0x0A, 0x22, 0x0A))
    )

    val BLUEPRINT = Def(
        "blueprint", "Blueprint",
        paper = c(0xFF0E2A4E, 0xFF081B33), case = c(0xFF173B66, 0xFF102A49), ink = c(0xFFDCEBFF, 0xFFDCEBFF),
        hi = c(0xFF2A507F, 0xFF1E3E66), lo = c(0xFF08203C, 0xFF04101F), halo = c(0xFF08203C, 0xFF04101F),
        rubric = c(0xFF7FD4FF, 0xFF7FD4FF), field = c(0xFF0A2241, 0xFF06162B), scrim = c(0xC8020A18, 0xD4010812),
        railFill = 0xFF173B66.toInt(), railHi = 0xFF2A507F.toInt(), railLo = 0xFF08203C.toInt(), railInk = 0xFFDCEBFF.toInt(),
        undoToastFill = 0xFF0E2A4E.toInt(), undoToastInk = 0xFFDCEBFF.toInt(),
        wallDay = arrayOf(rgb(0x0A, 0x22, 0x40), rgb(0x12, 0x33, 0x5C), rgb(0x1C, 0x46, 0x7A)),
        wallNight = arrayOf(rgb(0x06, 0x16, 0x2C), rgb(0x0A, 0x22, 0x40), rgb(0x12, 0x33, 0x5C))
    )

    val SUNSET = Def(
        "sunset", "Sunset",
        paper = c(0xFFFCEFE0, 0xFF2A1C22), case = c(0xFFF4D9C2, 0xFF3A2630), ink = c(0xFF4A2338, 0xFFF6E2D6),
        hi = c(0xFFFFF6ED, 0xFF5A3A48), lo = c(0xFFC98A6E, 0xFF140A10), halo = c(0xFFFCEFE0, 0xFF140A10),
        rubric = c(0xFFE0452A, 0xFFFF9B6A), field = c(0xFFFFFFFF, 0xFF140A10), scrim = c(0xC8301018, 0xC8000000),
        railFill = 0xFFF4D9C2.toInt(), railHi = 0xFFFFF6ED.toInt(), railLo = 0xFFC98A6E.toInt(), railInk = 0xFF4A2338.toInt(),
        undoToastFill = 0xFFFCEFE0.toInt(), undoToastInk = 0xFF4A2338.toInt(),
        wallDay = arrayOf(rgb(0xE8, 0x6A, 0x3C), rgb(0xF2, 0x9A, 0x5E), rgb(0xF7, 0xC3, 0x86)),
        wallNight = arrayOf(rgb(0x3A, 0x1E, 0x2E), rgb(0x5A, 0x2C, 0x3E), rgb(0x7E, 0x40, 0x4E))
    )

    val GRAPE = Def(
        "grape", "Grape",
        paper = c(0xFFEDE4F6, 0xFF231A30), case = c(0xFFD9CBEC, 0xFF32264A), ink = c(0xFF2E1A4A, 0xFFEADFF8),
        hi = c(0xFFF7F1FF, 0xFF473763), lo = c(0xFFA489C4, 0xFF120C1C), halo = c(0xFFEDE4F6, 0xFF120C1C),
        rubric = c(0xFF8A2BE2, 0xFFC79BFF), field = c(0xFFFFFFFF, 0xFF120C1C), scrim = c(0xC8180A28, 0xC8000000),
        railFill = 0xFFD9CBEC.toInt(), railHi = 0xFFF7F1FF.toInt(), railLo = 0xFFA489C4.toInt(), railInk = 0xFF2E1A4A.toInt(),
        undoToastFill = 0xFFEDE4F6.toInt(), undoToastInk = 0xFF2E1A4A.toInt(),
        wallDay = arrayOf(rgb(0x4A, 0x2C, 0x70), rgb(0x66, 0x40, 0x98), rgb(0x86, 0x5C, 0xBE)),
        wallNight = arrayOf(rgb(0x20, 0x16, 0x30), rgb(0x2E, 0x20, 0x44), rgb(0x40, 0x2E, 0x60))
    )

    val GREYBOX = Def(
        "greybox", "Greybox",
        paper = c(0xFFFFFFFF, 0xFF000000), case = c(0xFFE6E6E6, 0xFF1A1A1A), ink = c(0xFF000000, 0xFFF0F0F0),
        hi = c(0xFFFFFFFF, 0xFF3A3A3A), lo = c(0xFF9A9A9A, 0xFF0A0A0A), halo = c(0xFFFFFFFF, 0xFF0A0A0A),
        rubric = c(0xFF000000, 0xFFFFFFFF), field = c(0xFFFFFFFF, 0xFF0E0E0E), scrim = c(0xC8202020, 0xC8000000),
        railFill = 0xFFE6E6E6.toInt(), railHi = 0xFFFFFFFF.toInt(), railLo = 0xFF9A9A9A.toInt(), railInk = 0xFF000000.toInt(),
        undoToastFill = 0xFFFFFFFF.toInt(), undoToastInk = 0xFF000000.toInt(),
        wallDay = arrayOf(rgb(0xBF, 0xBF, 0xBF), rgb(0xD4, 0xD4, 0xD4), rgb(0xE8, 0xE8, 0xE8)),
        wallNight = arrayOf(rgb(0x18, 0x18, 0x18), rgb(0x24, 0x24, 0x24), rgb(0x34, 0x34, 0x34))
    )

    val MONO = Def(
        "mono", "Mono",
        paper = c(0xFFFFFFFF, 0xFF161616), case = c(0xFFE6E6E6, 0xFF242424), ink = c(0xFF000000, 0xFFF0F0F0),
        hi = c(0xFFFFFFFF, 0xFF3A3A3A), lo = c(0xFF9A9A9A, 0xFF0A0A0A), halo = c(0xFFFFFFFF, 0xFF0A0A0A),
        rubric = c(0xFF000000, 0xFFFFFFFF), field = c(0xFFFFFFFF, 0xFF0E0E0E), scrim = c(0xC8202020, 0xC8000000),
        railFill = 0xFFE6E6E6.toInt(), railHi = 0xFFFFFFFF.toInt(), railLo = 0xFF9A9A9A.toInt(), railInk = 0xFF000000.toInt(),
        undoToastFill = 0xFFFFFFFF.toInt(), undoToastInk = 0xFF000000.toInt(),
        wallDay = arrayOf(rgb(0xBF, 0xBF, 0xBF), rgb(0xD4, 0xD4, 0xD4), rgb(0xE8, 0xE8, 0xE8)),
        wallNight = arrayOf(rgb(0x18, 0x18, 0x18), rgb(0x24, 0x24, 0x24), rgb(0x34, 0x34, 0x34))
    )

    val PINSTRIPE = Def(
        "pinstripe", "Pinstripe",
        paper = c(0xFFF8F8F8, 0xFF1A1A1A), case = c(0xFFE0E0E0, 0xFF242424), ink = c(0xFF1A1A1A, 0xFFF0F0F0),
        hi = c(0xFFFFFFFF, 0xFF3A3A3A), lo = c(0xFF9A9A9A, 0xFF0A0A0A), halo = c(0xFFF8F8F8, 0xFF0A0A0A),
        rubric = c(0xFF1A1A1A, 0xFFFFFFFF), field = c(0xFFFFFFFF, 0xFF121212), scrim = c(0xC8202020, 0xC8000000),
        railFill = 0xFFE0E0E0.toInt(), railHi = 0xFFFFFFFF.toInt(), railLo = 0xFF9A9A9A.toInt(), railInk = 0xFF1A1A1A.toInt(),
        undoToastFill = 0xFFF8F8F8.toInt(), undoToastInk = 0xFF1A1A1A.toInt(),
        wallDay = arrayOf(rgb(0xD4, 0xD4, 0xD4), rgb(0xE0, 0xE0, 0xE0), rgb(0xEC, 0xEC, 0xEC)),
        wallNight = arrayOf(rgb(0x18, 0x18, 0x18), rgb(0x24, 0x24, 0x24), rgb(0x34, 0x34, 0x34))
    )

    val TealDesk = Def(
        "tealdesk", "Teal Desk",
        paper = c(0xFFD6D7D3, 0xFF2B3033), case = c(0xFFC8CAC5, 0xFF3A4145), ink = c(0xFF101414, 0xFFEDEFF0),
        hi = c(0xFFFFFFFF, 0xFF6A757B), lo = c(0xFF5C6060, 0xFF9AA4A9), halo = c(0xFFD6D7D3, 0xFF14181A),
        rubric = c(0xFFA3142E, 0xFFFF9A90), field = c(0xFFFFFFFF, 0xFF1B1F21), scrim = c(0xB0002B2B, 0xC8000000),
        railFill = 0xFFC8CAC5.toInt(), railHi = 0xFFFFFFFF.toInt(), railLo = 0xFF7C807C.toInt(), railInk = 0xFF101414.toInt(),
        undoToastFill = 0xFFD6D7D3.toInt(), undoToastInk = 0xFF101414.toInt(),
        wallDay = arrayOf(rgb(0x00, 0x7C, 0x7C), rgb(0x00, 0x7C, 0x7C), rgb(0x00, 0x7C, 0x7C)),
        wallNight = arrayOf(rgb(0x00, 0x3A, 0x3E), rgb(0x00, 0x3A, 0x3E), rgb(0x00, 0x3A, 0x3E))
    )

    val GLASSPHONE = Def(
        "glassphone", "Glassphone",
        paper = c(0xFF20304A, 0xFF121926), case = c(0xFF2B3E5E, 0xFF1B2638), ink = c(0xFFF2F6FC, 0xFFE6ECF5),
        hi = c(0xFF5B7399, 0xFF3A4E6C), lo = c(0xFFA9B9D0, 0xFF93A3BA), halo = c(0xFF0C1626, 0xFF05090F),
        rubric = c(0xFFFF9A90, 0xFFFF9A90), field = c(0xFF141E30, 0xFF0A101A), scrim = c(0xB8060C16, 0xC8000000),
        railFill = 0xFF31486C.toInt(), railHi = 0xFF6F8CB8.toInt(), railLo = 0xFF1A2740.toInt(), railInk = 0xFFF2F6FC.toInt(),
        undoToastFill = 0xFF20304A.toInt(), undoToastInk = 0xFFF2F6FC.toInt(),
        wallDay = arrayOf(rgb(0x0C, 0x1C, 0x38), rgb(0x1B, 0x3F, 0x73), rgb(0x3F, 0x7C, 0xC0)),
        wallNight = arrayOf(rgb(0x05, 0x0A, 0x14), rgb(0x0D, 0x1E, 0x38), rgb(0x1E, 0x3F, 0x66))
    )

    val builtIn = listOf(MAC, MIDNIGHT, PAPER, TERMINAL, BLUEPRINT, SUNSET, GRAPE, MONO, GREYBOX, TealDesk, PINSTRIPE, GLASSPHONE)
    /** Every built-in theme. */
    val all: List<Def> get() = builtIn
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

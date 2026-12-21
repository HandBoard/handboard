package com.handboard.launcher.board

import android.graphics.Color

/**
 * Central Board colour tokens with a day/night swap (handover §color). Chrome, labels and the
 * wallpaper read these; app tile art uses the fixed classic-16 palette and does not change with night.
 */
object BoardTheme {
    var night = false

    val paper get() = if (night) 0xFF2A261C.toInt() else 0xFFF8F4E4.toInt()
    val case get() = if (night) 0xFF3A3626.toInt() else 0xFFDAD2B4.toInt()
    val ink get() = if (night) 0xFFEFE6C8.toInt() else 0xFF1C1A14.toInt()
    val hi get() = if (night) 0xFF58503A.toInt() else 0xFFF3EEDB.toInt()
    val lo get() = if (night) 0xFF14120C.toInt() else 0xFF9B9274.toInt()
    val halo get() = if (night) 0xFF14120C.toInt() else 0xFFF8F4E4.toInt()
    val rubric get() = if (night) 0xFFFF8A7A.toInt() else 0xFFDD0806.toInt()
    val line = Color.BLACK
    val field get() = if (night) 0xFF14120C.toInt() else Color.WHITE
    // The dock rail keeps its cream identity in both day and night.
    val railFill = 0xFFDAD2B4.toInt()
    val railHi = 0xFFF3EEDB.toInt()
    val railLo = 0xFF9B9274.toInt()
    val railInk = 0xFF1C1A14.toInt()
    val scrim get() = if (night) 0xC8000000.toInt() else 0xC8142028.toInt()

    // wallpaper: three dither tones, dark(top) -> base(mid) -> light(bottom)
    val wallDark get() = if (night) intArrayOf(0x22, 0x2F, 0x35) else intArrayOf(0x3F, 0x6F, 0x80)
    val wallBase get() = if (night) intArrayOf(0x2E, 0x3F, 0x46) else intArrayOf(0x5E, 0x8C, 0x99)
    val wallLight get() = if (night) intArrayOf(0x3A, 0x53, 0x5C) else intArrayOf(0x7F, 0xA9, 0xB5)
}

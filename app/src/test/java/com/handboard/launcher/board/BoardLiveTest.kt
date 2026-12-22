package com.handboard.launcher.board

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** No setting may be shown that does nothing. */
class BoardLiveTest {
    private val source = listOf("src/main/java", "app/src/main/java").map { File(it, "com/handboard/launcher/board") }.first { it.isDirectory }
        .listFiles { f -> f.name.endsWith(".kt") && f.name !in setOf("BoardSettings.kt", "BoardSettingsSpec.kt", "BoardPreview.kt", "BoardLive.kt") }!!
        .joinToString("\n") { it.readText().replace(Regex("(?m)//.*$"), "") }

    @Test
    fun everyShownSettingIsReadByTheLauncher() {
        for (key in BoardLive.KEYS) assertTrue("nothing reads set:$key", Regex("\"(set:)?" + key + "\"").containsMatchIn(source))
    }

    @Test
    fun everyKeyIsARowAndTheRestIsHidden() {
        val rows = BoardSettingsSpec.ROWS.mapNotNull { it.key }.toSet()
        for (key in BoardLive.KEYS) assertTrue("no row for $key", key in rows)
        assertFalse(BoardLive.shown("toggle", "gridRows", false))
        assertFalse(BoardLive.shown("action", null, false))
        assertTrue(BoardLive.shown("slider", "homeIconSize", false))
    }

    @Test
    fun aBigIconStaysInItsPlace() {
        assertTrue(BoardLiveSize.scale(1.5f, 60f, 64f, 78f, 108f, 24f) * 60f <= 74.01f)      // not into the neighbour
        assertTrue(BoardLiveSize.scale(1.5f, 60f, 64f, 200f, 90f, 24f) < 1.05f)               // room for the name
        assertTrue(BoardLiveSize.scale(0.6f, 60f, 64f, 78f, 108f, 24f) == 0.6f)
        assertTrue(BoardLiveSize.scale(1.2f, 60f, 64f, 200f, 200f, 24f) == 1.2f)
    }
}

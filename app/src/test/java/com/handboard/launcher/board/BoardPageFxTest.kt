package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Page turns: effect transforms, spring speed, reduce motion. */
class BoardPageFxTest {
    private val w = 1080f
    private val h = 1920f
    private val effects = BoardPageFx.Effect.values().toList()

    @Test
    fun everyEffectIsRestingAtZero() {
        val out = BoardPageFx.Pose()
        effects.forEach { fx ->
            listOf(0f, -0f).forEach { p ->
                val pose = BoardPageFx.pose(fx, p, w, h, out)
                assertSame(out, pose)
                assertEquals(fx.label, 0f, pose.tx, 0f)
                assertEquals(fx.label, 0f, pose.ty, 0f)
                assertEquals(fx.label, 1f, pose.sx, 0f)
                assertEquals(fx.label, 1f, pose.sy, 0f)
                assertEquals(fx.label, 1f, pose.alpha, 0f)
                assertFalse(fx.label, BoardPageFx.hidden(pose, w))
            }
        }
    }

    @Test
    fun everyEffectIsGoneAtOne() {
        val out = BoardPageFx.Pose()
        effects.forEach { fx ->
            listOf(1f, -1f).forEach { p ->
                val pose = BoardPageFx.pose(fx, p, w, h, out)
                assertTrue("${fx.label} $p", BoardPageFx.hidden(pose, w))
                assertEquals("${fx.label} $p", 0f, pose.ty, 0f)
                assertTrue(pose.sx in 0f..1f && pose.sy in 0f..1f)
                assertTrue(pose.px in 0f..w && pose.py in 0f..h)
                assertTrue(pose.alpha in 0f..1f)
            }
        }
    }

    @Test
    fun exactPosesAtOne() {
        val o = BoardPageFx.Pose()
        BoardPageFx.pose(BoardPageFx.Effect.STANDARD, 1f, w, h, o)
        assertEquals(w, o.tx, 0f)
        assertEquals(1f, o.alpha, 0f)
        BoardPageFx.pose(BoardPageFx.Effect.STANDARD, -1f, w, h, o)
        assertEquals(-w, o.tx, 0f)
        BoardPageFx.pose(BoardPageFx.Effect.FADE, 1f, w, h, o)
        assertEquals(0f, o.tx, 0f)
        assertEquals(0f, o.alpha, 0f)
        BoardPageFx.pose(BoardPageFx.Effect.STACK, -1f, w, h, o)
        assertEquals(-w, o.tx, 0f)
        assertEquals(1f, o.alpha, 0f)
        BoardPageFx.pose(BoardPageFx.Effect.STACK, 1f, w, h, o)
        assertEquals(0f, o.tx, 0f)
        assertEquals(0f, o.alpha, 0f)
        BoardPageFx.pose(BoardPageFx.Effect.FLIP, 1f, w, h, o)
        assertEquals(0f, o.alpha, 0f)
    }

    @Test
    fun inBetweenStaysInBounds() {
        val o = BoardPageFx.Pose()
        listOf(-0.75f, -0.5f, -0.25f, 0.1f, 0.25f, 0.5f, 0.9f).forEach { p ->
            effects.forEach { fx ->
                BoardPageFx.pose(fx, p, w, h, o)
                assertTrue("${fx.label} $p", o.alpha in 0f..1f)
                assertTrue("${fx.label} $p", o.sx in 0f..1f && o.sy in 0f..1f)
                assertTrue("${fx.label} $p", kotlin.math.abs(o.tx) <= w)
                assertTrue("${fx.label} $p", kotlin.math.abs(o.ty) <= h)
            }
            BoardPageFx.pose(BoardPageFx.Effect.STANDARD, p, w, h, o)
            assertEquals(p * w, o.tx, 0f)
            assertEquals(1f, o.alpha, 0f)
            BoardPageFx.pose(BoardPageFx.Effect.ZOOM, p, w, h, o)
            assertTrue(o.sx < 1f)
        }
    }

    @Test
    fun beyondOneIsClamped() {
        val a = BoardPageFx.Pose()
        val b = BoardPageFx.Pose()
        effects.forEach { fx ->
            listOf(1.5f to 1f, -3f to -1f).forEach { (far, edge) ->
                BoardPageFx.pose(fx, far, w, h, a)
                BoardPageFx.pose(fx, edge, w, h, b)
                assertEquals(b.tx, a.tx, 0f)
                assertEquals(b.ty, a.ty, 0f)
                assertEquals(b.sx, a.sx, 0f)
                assertEquals(b.sy, a.sy, 0f)
                assertEquals(b.alpha, a.alpha, 0f)
            }
        }
    }

    @Test
    fun alphaByteRounds() {
        assertEquals(255, BoardPageFx.alphaByte(1f))
        assertEquals(0, BoardPageFx.alphaByte(0f))
        assertEquals(128, BoardPageFx.alphaByte(0.5f))
        assertEquals(0, BoardPageFx.alphaByte(-1f))
        assertEquals(255, BoardPageFx.alphaByte(2f))
    }

    @Test
    fun reduceMotionWins() {
        effects.forEach { fx ->
            assertEquals(BoardPageFx.Effect.STANDARD, BoardPageFx.forDraw(fx, true))
            assertEquals(fx, BoardPageFx.forDraw(fx, false))
            val on = mapOf<String, Any?>("set:scrollFx" to fx.label, "set:still" to true)
            val off = mapOf<String, Any?>("set:scrollFx" to fx.label, "set:still" to false)
            assertEquals(BoardPageFx.Effect.STANDARD, BoardPageFx.fromPrefs(on))
            assertEquals(fx, BoardPageFx.fromPrefs(off))
        }
    }

    @Test
    fun effectSavesAndLoads() {
        effects.forEach { assertEquals(it, BoardPageFx.effect(it.label)) }
        assertEquals(BoardPageFx.Effect.FADE, BoardPageFx.effect(" fade "))
        assertEquals(BoardPageFx.Effect.CUBE_IN, BoardPageFx.effect("CUBE IN"))
        listOf<Any?>(null, "", "Spin", 3, true, listOf("Fade")).forEach {
            assertEquals(BoardPageFx.Effect.STANDARD, BoardPageFx.effect(it))
        }
    }

    @Test
    fun choicesMatchTheRowAndExistOnce() {
        val labels = BoardPageFx.effects().map { it.first }
        assertEquals(listOf("Standard", "Zoom", "Cube in", "Cube out", "Stack", "Carousel", "Flip", "Wave", "Fade"), labels)
        labels.forEach { l -> assertEquals(1, labels.count { it == l }) }
        BoardPageFx.effects().forEach { assertEquals(it.first, it.second) }
        assertEquals("Scroll effect", BoardPageFx.FX_ROW)
        assertEquals("Scroll speed", BoardPageFx.SPEED_ROW)
    }

    @Test
    fun speedLevelParses() {
        assertEquals(5, BoardPageFx.level(null))
        assertEquals(7, BoardPageFx.level(7))
        assertEquals(7, BoardPageFx.level(7L))
        assertEquals(6, BoardPageFx.level(6.9))
        assertEquals(3, BoardPageFx.level(" 3 "))
        assertEquals(1, BoardPageFx.level(0))
        assertEquals(10, BoardPageFx.level(42))
        assertEquals(5, BoardPageFx.level("fast"))
        assertEquals(5, BoardPageFx.level(true))
    }

    @Test
    fun speedStaysInSafeBounds() {
        assertEquals(1f, BoardPageFx.rate(BoardPageFx.DEFAULT_LEVEL), 0f)
        assertTrue(BoardPageFx.MIN_RATE > 0f)
        assertEquals(BoardPageFx.MIN_RATE, BoardPageFx.rate(1), 0f)
        assertEquals(BoardPageFx.MAX_RATE, BoardPageFx.rate(10), 0f)
        (1..10).forEach { l ->
            assertTrue(BoardPageFx.rate(l) in BoardPageFx.MIN_RATE..BoardPageFx.MAX_RATE)
        }
        (1..9).forEach { l -> assertTrue(BoardPageFx.rate(l + 1) > BoardPageFx.rate(l)) }
        assertEquals(BoardPageFx.rate(1), BoardPageFx.rate(-3), 0f)
        assertEquals(BoardPageFx.rate(10), BoardPageFx.rate(99), 0f)
        assertEquals(0.2f, BoardPageFx.time(10, 0.1f), 1e-6f)
        assertEquals(0.05f, BoardPageFx.time(1, 0.1f), 1e-6f)
        assertEquals(500f, BoardPageFx.fling(10, 1000f), 1e-3f)
    }

    @Test
    fun speedDrivesThePageSpring() {
        val from = 300f
        listOf(0f, -2400f, 1800f).forEach { v ->
            listOf(0f, 0.05f, 0.1f, 0.3f).forEach { t ->
                assertEquals(BoardPaging.spring(from, v, t), BoardPageFx.spring(from, v, t, 5), 0f)
                (1..10).forEach { l ->
                    val r = BoardPageFx.rate(l)
                    assertEquals(BoardPaging.spring(from, v / r, t * r), BoardPageFx.spring(from, v, t, l), 0f)
                }
            }
        }
    }

    @Test
    fun oldSavedPrefsLoadUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "set:gridRows" to 5, "set:wpDim" to true
        )
        val copy = HashMap(old)
        assertEquals(BoardPageFx.Effect.STANDARD, BoardPageFx.fromPrefs(old))
        assertEquals(5, BoardPageFx.level(old[BoardPageFx.SPEED_KEY]))
        assertEquals(copy, old)
        val stored = mapOf<String, Any?>("set:scrollFx" to "Cube in", "set:scrollSpeed" to 8)
        assertEquals(BoardPageFx.Effect.CUBE_IN, BoardPageFx.fromPrefs(stored))
        assertEquals(8, BoardPageFx.level(stored["set:scrollSpeed"]))
    }

    @Test
    fun keysExistOnce() {
        assertEquals("set:scrollFx", BoardPageFx.FX_KEY)
        assertEquals("set:scrollSpeed", BoardPageFx.SPEED_KEY)
        assertEquals("set:still", BoardPageFx.STILL_KEY)
        assertEquals(1, BoardLive.KEYS.count { it == BoardPageFx.FX_KEY.removePrefix("set:") })
        assertEquals(1, BoardLive.KEYS.count { it == BoardPageFx.SPEED_KEY.removePrefix("set:") })
        listOf("set:animSpeed", "set:infinite", "set:overscroll", "set:dockInfinite", "set:wpScroll").forEach {
            assertNotEquals(it, BoardPageFx.FX_KEY)
            assertNotEquals(it, BoardPageFx.SPEED_KEY)
        }
    }
}

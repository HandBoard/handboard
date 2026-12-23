package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Page indicator: four styles, scrub to a page, a place clear of the dock. */
class BoardPageIndicatorTest {
    private val styles = BoardPageIndicator.Style.values().toList()
    private val drawn = styles.filter { it != BoardPageIndicator.Style.NONE }
    private val density = 2.75f
    private val dotPx = 6f * density
    private val textPx = 30f * density
    private val linePx = 20f * density
    private val minTarget = BoardA11yTargets.minPx(density)

    @Test
    fun defaultIsDotsAboveDock() {
        val look = BoardPageIndicator.look(emptyMap<String, Any?>())
        assertEquals(BoardPageIndicator.Style.DOTS, look.style)
        assertEquals(BoardPageIndicator.Place.ABOVE_DOCK, look.place)
        assertTrue(BoardPageIndicator.isDefault(look))
    }

    @Test
    fun choicesSaveAndLoad() {
        val saved = mapOf<String, Any?>("set:piStyle" to "Numbers", "set:piPos" to "Top of screen")
        val look = BoardPageIndicator.look(saved)
        assertEquals(BoardPageIndicator.Style.NUMBERS, look.style)
        assertEquals(BoardPageIndicator.Place.TOP, look.place)
        assertFalse(BoardPageIndicator.isDefault(look))
        styles.forEach { assertEquals(it, BoardPageIndicator.style(it.label)) }
        BoardPageIndicator.Place.values().forEach { assertEquals(it, BoardPageIndicator.place(it.label)) }
        assertEquals(BoardPageIndicator.Style.LINE, BoardPageIndicator.style(" line "))
        assertEquals(BoardPageIndicator.Place.TOP, BoardPageIndicator.place("TOP OF SCREEN"))
    }

    @Test
    fun unknownFallsBack() {
        listOf<Any?>(null, "", "Bars", 2, true, listOf("Line")).forEach {
            assertEquals(BoardPageIndicator.Style.DOTS, BoardPageIndicator.style(it))
            assertEquals(BoardPageIndicator.Place.ABOVE_DOCK, BoardPageIndicator.place(it))
        }
    }

    @Test
    fun oldSavedPrefsLoadUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "set:piColor" to "#FFFFFF",
            "set:piFade" to false, "set:gridRows" to 5, "set:dockPages" to 2
        )
        val copy = HashMap(old)
        assertTrue(BoardPageIndicator.isDefault(BoardPageIndicator.look(old)))
        assertEquals(copy, old)
    }

    @Test
    fun keysAndChoicesExistOnce() {
        assertEquals("set:piStyle", BoardPageIndicator.STYLE_KEY)
        assertEquals("set:piPos", BoardPageIndicator.POS_KEY)
        assertNotEquals(BoardPageIndicator.STYLE_KEY, BoardPageIndicator.POS_KEY)
        listOf("set:piColor", "set:piFade", "set:dockPages", "set:homePageList").forEach {
            assertNotEquals(it, BoardPageIndicator.STYLE_KEY)
            assertNotEquals(it, BoardPageIndicator.POS_KEY)
        }
        val labels = BoardPageIndicator.styles().map { it.first }
        assertEquals(listOf("Dots", "Line", "Numbers", "None"), labels)
        labels.forEach { l -> assertEquals(1, labels.count { it == l }) }
        BoardPageIndicator.styles().forEach { assertEquals(it.first, it.second) }
        val places = BoardPageIndicator.places().map { it.first }
        assertEquals(listOf("Above dock", "Top of screen"), places)
        places.forEach { l -> assertEquals(1, places.count { it == l }) }
        BoardPageIndicator.places().forEach { assertEquals(it.first, it.second) }
    }

    @Test
    fun positionMapsToPageAtBothEnds() {
        val left = 100f
        val width = 240f
        (2..12).forEach { n ->
            assertEquals(0, BoardPageIndicator.pageAt(left, left, width, n))
            assertEquals(0, BoardPageIndicator.pageAt(left - 50f, left, width, n))
            assertEquals(n - 1, BoardPageIndicator.pageAt(left + width, left, width, n))
            assertEquals(n - 1, BoardPageIndicator.pageAt(left + width + 50f, left, width, n))
            (0 until n).forEach { p ->
                assertEquals(p, BoardPageIndicator.pageAt(left + (p + 0.5f) * width / n, left, width, n))
            }
        }
        assertEquals(1, BoardPageIndicator.pageAt(left + width / 2f, left, width, 2))
        assertEquals(0, BoardPageIndicator.pageAt(500f, left, width, 1))
        assertEquals(0, BoardPageIndicator.pageAt(500f, left, 0f, 5))
        assertEquals(0f, BoardPageIndicator.fraction(0f, left, width), 0f)
        assertEquals(1f, BoardPageIndicator.fraction(9999f, left, width), 0f)
    }

    @Test
    fun everyStyleFitsOneToTwelvePages() {
        listOf(96f, 240f, 320f, 600f).map { it * density }.forEach { room ->
            (1..12).forEach { n ->
                styles.forEach { s ->
                    val w = BoardPageIndicator.width(s, n, dotPx, textPx, room)
                    assertTrue(w >= 0f && w <= room)
                    if (BoardPageIndicator.draws(s, n)) {
                        assertTrue(w > 0f)
                        assertTrue(BoardPageIndicator.height(s, dotPx, linePx, minTarget) >= minTarget)
                        val hit = BoardPageIndicator.hitWidth(w, minTarget, room)
                        assertTrue(hit >= minOf(minTarget, room) && hit <= room)
                        if (s == BoardPageIndicator.Style.DOTS || s == BoardPageIndicator.Style.LINE) {
                            val step = BoardPageIndicator.step(w, n)
                            assertTrue(step * n <= room + 0.01f)
                            val d = BoardPageIndicator.dot(dotPx, step)
                            assertTrue(d > 0f && d <= step)
                        }
                    }
                }
            }
        }
        drawn.forEach { assertFalse(BoardPageIndicator.draws(it, 1)) }
    }

    @Test
    fun hiddenDrawsAndCatchesNothing() {
        val none = BoardPageIndicator.Style.NONE
        (1..12).forEach { n ->
            assertFalse(BoardPageIndicator.draws(none, n))
            assertEquals(0f, BoardPageIndicator.width(none, n, dotPx, textPx, 1000f), 0f)
            assertFalse(BoardPageIndicator.catches(none, n, 500f, 500f, 0f, 0f, 2000f, 2000f))
        }
        assertEquals(0f, BoardPageIndicator.height(none, dotPx, linePx, minTarget), 0f)
        assertEquals(0f, BoardPageIndicator.hitWidth(0f, minTarget, 1000f), 0f)
        drawn.forEach { s ->
            assertTrue(BoardPageIndicator.catches(s, 3, 50f, 50f, 0f, 0f, 100f, 100f))
            assertFalse(BoardPageIndicator.catches(s, 3, 150f, 50f, 0f, 0f, 100f, 100f))
            assertFalse(BoardPageIndicator.catches(s, 1, 50f, 50f, 0f, 0f, 100f, 100f))
        }
    }

    @Test
    fun stripStaysClearOfTheDock() {
        // status px, dock top px: phone portrait, phone landscape, foldable closed, foldable open,
        // tablet landscape with side rail (dock top = window bottom minus nav), split screen half
        val cases = listOf(
            floatArrayOf(77f, 2000f), floatArrayOf(77f, 800f), floatArrayOf(70f, 1900f),
            floatArrayOf(70f, 1700f), floatArrayOf(56f, 1500f), floatArrayOf(77f, 900f)
        )
        val gap = 8f * density
        drawn.forEach { s ->
            val h = BoardPageIndicator.height(s, dotPx, linePx, minTarget)
            cases.forEach { (status, dockTop) ->
                val above = BoardPageIndicator.top(BoardPageIndicator.Place.ABOVE_DOCK, h, status, dockTop, gap)
                assertTrue(above >= status)
                assertTrue(above + h <= dockTop - gap + 0.01f)
                val top = BoardPageIndicator.top(BoardPageIndicator.Place.TOP, h, status, dockTop, gap)
                assertTrue(top >= status)
                assertTrue(top + h <= dockTop)
            }
        }
        assertEquals(500f, BoardPageIndicator.left(100f, 1100f, 200f), 0.001f)
    }

    @Test
    fun textForNumbersAndTalkBack() {
        assertEquals("1 / 3", BoardPageIndicator.numbers(0, 3))
        assertEquals("12 / 12", BoardPageIndicator.numbers(11, 12))
        assertEquals("Page indicator, page 2 of 4", BoardPageIndicator.spoken(1, 4))
        assertTrue(BoardPageIndicator.spoken(0, 2).startsWith(BoardPageIndicator.LABEL))
    }
}

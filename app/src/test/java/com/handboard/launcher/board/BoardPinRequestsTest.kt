package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Apps can pin shortcuts and widgets to the home screen. */
class BoardPinRequestsTest {
    private val key: (String) -> String = { it }
    private val fitsThree: (List<String>) -> Boolean = { it.size <= 3 }

    @Test
    fun firstFreeSpotThenNewPage() {
        val s = BoardPinRequests.token("com.example.web", "page1")
        val roomFirst = listOf(listOf("a:one"), listOf("a:two", "a:three", "a:four"))
        assertEquals(listOf(listOf("a:one", s), listOf("a:two", "a:three", "a:four")),
            BoardPinRequests.place(roomFirst, s, key, fitsThree))

        val pages = listOf(listOf("a:one", "a:two", "a:three"), listOf("a:four"))
        val placed = BoardPinRequests.place(pages, s, key, fitsThree)
        assertEquals(listOf(listOf("a:one", "a:two", "a:three"), listOf("a:four", s)), placed)
        assertEquals(1, BoardPinRequests.pageOf(placed, s, key))

        val full = listOf(listOf("a:one", "a:two", "a:three"), listOf("a:four", "f:Work", "w:12"))
        val grown = BoardPinRequests.place(full, s, key, fitsThree)
        assertEquals(3, grown.size)
        assertEquals(full, grown.take(2))
        assertEquals(listOf(s), grown[2])
        assertEquals(2, BoardPinRequests.pageOf(grown, s, key))

        assertEquals(listOf(listOf(s)), BoardPinRequests.place(emptyList<List<String>>(), s, key, fitsThree))
        assertEquals(-1, BoardPinRequests.pageOf(pages, s, key))
    }

    @Test
    fun placingTheSameItemTwiceKeepsOneCopy() {
        val s = BoardPinRequests.token("com.example.web", "page1")
        val once = BoardPinRequests.place(listOf(listOf("a:one")), s, key, fitsThree)
        val twice = BoardPinRequests.place(once, s, key, fitsThree)
        assertSame(once, twice)
        assertEquals(1, twice.flatten().count { it == s })
    }

    @Test
    fun cancelledRequestChangesNothing() {
        val pages = listOf(listOf("a:one", "f:Work"), listOf("w:12"))
        val s = BoardPinRequests.token("com.example.web", "page1")
        val after = BoardPinRequests.outcome(pages, s, false, key, fitsThree)
        assertSame(pages, after)
        assertEquals(listOf(listOf("a:one", "f:Work"), listOf("w:12")), after)
        val added = BoardPinRequests.outcome(pages, s, true, key, fitsThree)
        assertEquals(1, added.flatten().count { it == s })
    }

    @Test
    fun switchesGateEachKind() {
        val defaults = BoardPinRequests.allow(emptyMap<String, Any?>())
        assertEquals(BoardPinRequests.Allow(), defaults)
        assertTrue(BoardPinRequests.allowed(defaults, BoardPinRequests.Kind.SHORTCUT))
        assertTrue(BoardPinRequests.allowed(defaults, BoardPinRequests.Kind.WIDGET))

        val noShortcuts = BoardPinRequests.allow(mapOf<String, Any?>("set:wPinSc" to false))
        assertFalse(BoardPinRequests.allowed(noShortcuts, BoardPinRequests.Kind.SHORTCUT))
        assertTrue(BoardPinRequests.allowed(noShortcuts, BoardPinRequests.Kind.WIDGET))

        val noWidgets = BoardPinRequests.allow(mapOf<String, Any?>("set:wPinReq" to "false"))
        assertTrue(BoardPinRequests.allowed(noWidgets, BoardPinRequests.Kind.SHORTCUT))
        assertFalse(BoardPinRequests.allowed(noWidgets, BoardPinRequests.Kind.WIDGET))

        val odd = BoardPinRequests.allow(mapOf<String, Any?>("set:wPinSc" to 3, "set:wPinReq" to null))
        assertEquals(BoardPinRequests.Allow(), odd)
    }

    @Test
    fun tokensRoundTripAnyId() {
        val ids = listOf("plain", "a/b,c%d", "space here", "é-ü_日本", "x.y_z-1")
        ids.forEach { id ->
            val t = BoardPinRequests.token("com.example.web", id)
            assertTrue(t.startsWith("s:com.example.web/"))
            val rest = t.substringAfter("s:com.example.web/")
            assertFalse(rest.contains(",") || rest.contains("/") || rest.contains(" ") || rest.contains(":"))
            val p = BoardPinRequests.parse(t)
            assertNotNull(p)
            assertEquals("com.example.web", p!!.pkg)
            assertEquals(id, p.id)
        }
        assertNull(BoardPinRequests.parse("a:com.example.web"))
        assertNull(BoardPinRequests.parse("f:Work"))
        assertNull(BoardPinRequests.parse("w:12"))
        assertNull(BoardPinRequests.parse("s:com.example.web"))
        assertNull(BoardPinRequests.parse("s:/page1"))
        assertNull(BoardPinRequests.parse("s:com.example.web/"))
        assertNull(BoardPinRequests.parse("s:com.example.web/%zz"))
        assertNull(BoardPinRequests.parse("s:com.example.web/%4"))
    }

    @Test
    fun pinnedItemsSurviveARestartInTheSavedForm() {
        val s = BoardPinRequests.token("com.example.web", "a,b")
        val savedOrder = listOf("a:com.example.mail", s, "f:Work", "w:12").joinToString(",")
        val loaded = savedOrder.split(",")
        assertEquals(4, loaded.size)
        assertEquals(s, loaded[1])
        val installed = setOf("com.example.web")
        assertEquals(loaded, BoardPinRequests.kept(loaded, setOf(s), installed))
        assertEquals(loaded, BoardPinRequests.kept(loaded, null, installed))
        assertEquals(loaded, BoardPinRequests.kept(loaded, emptySet(), emptySet()))
        assertEquals(listOf("a:com.example.mail", "f:Work", "w:12"),
            BoardPinRequests.kept(loaded, emptySet(), installed))
        assertEquals(listOf("s:broken"), BoardPinRequests.kept(listOf("s:broken"), emptySet(), installed))
    }

    @Test
    fun oldSavedPrefsLoadUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work,w:12",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "clabels" to "{\"com.example.mail\":\"Post\"}",
            "set:gridRows" to 5, "set:wSnap" to true, "homeWidgets" to "12:2x2"
        )
        assertEquals(BoardPinRequests.Allow(), BoardPinRequests.allow(old))
        val tokens = (old["order"] as String).split(",")
        assertEquals(tokens, BoardPinRequests.kept(tokens, emptySet(), setOf("com.example.mail")))
        tokens.forEach { assertNull(BoardPinRequests.parse(it)) }
        val pages = listOf(tokens)
        assertEquals(pages, BoardPinRequests.remove(pages, "s:none/x", key))
    }

    @Test
    fun renameAndRemove() {
        val s = BoardPinRequests.token("com.example.web", "page1")
        val other = BoardPinRequests.token("com.example.web", "page2")
        val labels = mapOf("com.example.mail" to "Post")
        val named = BoardPinRequests.renamed(labels, s, "  My page ")
        assertEquals("My page", BoardPinRequests.label(named, s, "Example Domain"))
        assertEquals("Post", named["com.example.mail"])
        val reset = BoardPinRequests.renamed(named, s, "   ")
        assertEquals(labels, reset)
        assertEquals("Example Domain", BoardPinRequests.label(reset, s, "Example Domain"))

        val pages = listOf(listOf("a:com.example.mail", s), listOf(other))
        val removed = BoardPinRequests.remove(pages, s, key)
        assertEquals(listOf(listOf("a:com.example.mail"), listOf(other)), removed)
        assertEquals(2, removed.size)
        val tokens = pages.flatten()
        assertEquals(listOf("page2"), BoardPinRequests.idsAfterRemove(tokens, "com.example.web", s))
        assertEquals(emptyList<String>(), BoardPinRequests.idsAfterRemove(listOf(s), "com.example.web", s))
    }

    @Test
    fun keysAndLabelsExistOnce() {
        assertEquals("set:wPinSc", BoardPinRequests.SHORTCUTS_KEY)
        assertEquals("set:wPinReq", BoardPinRequests.WIDGETS_KEY)
        assertEquals("s:", BoardPinRequests.PREFIX)
        val rows = BoardPinRequests.menuRows()
        assertEquals(1, rows.count { it == BoardPinRequests.RENAME_LABEL })
        assertEquals(1, rows.count { it == BoardPinRequests.REMOVE_LABEL })
        val window = listOf(BoardPinRequests.TITLE, BoardPinRequests.ADD_LABEL, BoardPinRequests.CANCEL_LABEL)
        window.forEach { l -> assertTrue(l.isNotBlank()); assertEquals(1, window.count { it == l }) }
    }
}

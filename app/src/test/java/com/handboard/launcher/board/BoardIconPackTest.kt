package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test of bolt D24: appfilter parser, lookup fallback and the saved icon pack choice. */
class BoardIconPackTest {

    private val sample = """
        <?xml version="1.0" encoding="utf-8"?>
        <resources>
          <iconback img1="back"/>
          <iconmask img1="mask"/>
          <scale factor="0.9"/>
          <item component="ComponentInfo{com.a.app/com.a.app.Main}" drawable="a_app"/>
          <item drawable='b_app' component='ComponentInfo{com.b.app/com.b.app.Home}'/>
          <calendar component="ComponentInfo{com.cal/com.cal.Main}" prefix="cal_"/>
        </resources>
    """.trimIndent()

    @Test
    fun parserMapsComponentsToDrawableNames() {
        val map = BoardAppFilter.parse(sample)
        assertEquals(2, map.size)
        assertEquals("a_app", map["com.a.app/com.a.app.Main"])
        assertEquals("b_app", map["com.b.app/com.b.app.Home"])
    }

    @Test
    fun parserIgnoresUnknownTags() {
        val map = BoardAppFilter.parse(sample)
        assertNull(map["com.cal/com.cal.Main"])
        assertTrue(map.values.none { it == "back" || it == "mask" || it == "cal_" })
    }

    @Test
    fun parserIgnoresMalformedItems() {
        val xml = """
            <item component="ComponentInfo{com.c/}" drawable="c"/>
            <item component="com.d/com.d.Main" drawable="d"/>
            <item component="ComponentInfo{com.e/com.e.Main}"/>
            <item drawable="f"/>
            <item component="ComponentInfo{com.g/com.g.Main}" drawable=""/>
            <item component="ComponentInfo{com.h/com.h.Main}" drawable="../x"/>
            <item component="ComponentInfo{com.i/com.i.Main" drawable="i"/>
            <item component="ComponentInfo{com.ok/com.ok.Main}" drawable="ok"/>
        """.trimIndent()
        assertEquals(mapOf("com.ok/com.ok.Main" to "ok"), BoardAppFilter.parse(xml))
    }

    @Test
    fun parserSurvivesEmptyAndGarbageInput() {
        assertTrue(BoardAppFilter.parse("").isEmpty())
        assertTrue(BoardAppFilter.parse("<<<>>> <item").isEmpty())
        assertTrue(BoardAppFilter.parse("\u0000\u0001 item = =").isEmpty())
    }

    @Test
    fun parserSkipsCommentedItems() {
        val xml = """
            <!-- <item component="ComponentInfo{com.x/com.x.M}" drawable="x"/> -->
            <item component="ComponentInfo{com.y/com.y.M}" drawable="y"/>
        """.trimIndent()
        assertEquals(mapOf("com.y/com.y.M" to "y"), BoardAppFilter.parse(xml))
    }

    @Test
    fun relativeClassNameGetsThePackage() {
        assertEquals("com.r/com.r.Main", BoardAppFilter.componentKey("ComponentInfo{com.r/.Main}"))
        assertNull(BoardAppFilter.componentKey("not a component"))
    }

    @Test
    fun firstEntryOfAComponentWins() {
        val xml = """
            <item component="ComponentInfo{com.k/com.k.M}" drawable="first"/>
            <item component="ComponentInfo{com.k/com.k.M}" drawable="second"/>
        """.trimIndent()
        val map = BoardAppFilter.parse(xml)
        assertEquals(1, map.size)
        assertEquals("first", map["com.k/com.k.M"])
    }

    @Test
    fun lookupFallsBackWhenComponentIsMissing() {
        val map = BoardAppFilter.parse(sample)
        assertEquals("a_app", BoardAppFilter.drawableFor(map, "com.a.app", "com.a.app.Main"))
        assertEquals("a_app", BoardAppFilter.drawableFor(map, "com.a.app", "com.a.app.Other"))
        assertEquals("a_app", BoardAppFilter.drawableFor(map, "com.a.app", null))
        assertNull(BoardAppFilter.drawableFor(map, "com.unknown", "com.unknown.Main"))
        assertNull(BoardAppFilter.drawableFor(map, "com.a", "com.a.Main"))
        assertNull(BoardAppFilter.drawableFor(emptyMap(), "com.a.app", null))
    }

    @Test
    fun packageIndexKeepsOneEntryPerPackage() {
        val xml = """
            <item component="ComponentInfo{com.p/com.p.One}" drawable="one"/>
            <item component="ComponentInfo{com.p/com.p.Two}" drawable="two"/>
            <item component="ComponentInfo{com.q/com.q.One}" drawable="q"/>
        """.trimIndent()
        val index = BoardAppFilter.packageIndex(BoardAppFilter.parse(xml))
        assertEquals(2, index.size)
        assertEquals("one", index["com.p"])
        assertEquals("q", index["com.q"])
    }

    @Test
    fun savedChoiceReadsOldDataAsThemeTiles() {
        assertEquals("", BoardIconPackChoice.saved(null))
        assertEquals("", BoardIconPackChoice.saved("   "))
        assertEquals("com.pack.one", BoardIconPackChoice.saved(" com.pack.one "))
        assertEquals("set:iconPack", BoardIconPackChoice.KEY)
    }

    @Test
    fun activePackFallsBackWhenGone() {
        val installed = listOf("com.pack.one", "com.pack.two")
        assertEquals("com.pack.one", BoardIconPackChoice.active("com.pack.one", installed))
        assertEquals("", BoardIconPackChoice.active("com.pack.gone", installed))
        assertEquals("", BoardIconPackChoice.active("", installed))
        assertEquals("", BoardIconPackChoice.active("com.pack.one", emptyList()))
    }

    @Test
    fun packListIsSortedAndHasEachPackOnce() {
        val list = BoardIconPackChoice.sorted(
            listOf(
                "com.z" to "zeta",
                "com.b" to "Beta",
                "com.a" to "alpha",
                "com.b" to "Beta again"
            )
        )
        assertEquals(listOf("com.a", "com.b", "com.z"), list.map { it.first })
        assertEquals(1, list.count { it.first == "com.b" })
    }
}

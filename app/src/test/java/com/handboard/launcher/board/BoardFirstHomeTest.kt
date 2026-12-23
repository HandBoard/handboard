package com.handboard.launcher.board

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quick setup: default apps, never over an existing layout, skippable. */
class BoardFirstHomeTest {
    private val installed = listOf(
        "app.calendar", "app.camera", "app.chrome", "app.clock", "app.contacts", "app.drive",
        "app.files", "app.gmail", "app.maps", "app.messages", "app.phone", "app.photos"
    )
    private val roles = mapOf(
        BoardFirstHome.Role.PHONE to listOf("app.phone"),
        BoardFirstHome.Role.MESSAGES to listOf("android", "app.messages"),
        BoardFirstHome.Role.BROWSER to listOf("app.chrome"),
        BoardFirstHome.Role.CAMERA to listOf("app.camera")
    )
    private val common = listOf(
        listOf("app.clock"), listOf("app.calendar"), listOf("app.contacts"), listOf("app.gmail"),
        listOf("app.maps"), listOf("app.photos"), listOf("missing.music"), listOf("app.settings")
    )
    private val commonPicks = listOf("app.clock", "app.calendar", "app.contacts", "app.gmail", "app.maps", "app.photos")

    @Test
    fun dockHasTheDefaultAppsInRoleOrder() {
        assertEquals(listOf("app.phone", "app.messages", "app.chrome", "app.camera"), BoardFirstHome.dock(roles, installed))
    }

    @Test
    fun missingDefaultAppLeavesNoHoleInTheDock() {
        val gaps = mapOf(
            BoardFirstHome.Role.PHONE to listOf("gone.dialer"),
            BoardFirstHome.Role.MESSAGES to listOf("app.messages"),
            BoardFirstHome.Role.BROWSER to listOf("app.chrome")
        )
        val dock = BoardFirstHome.dock(gaps, installed)
        assertEquals(listOf("app.messages", "app.chrome"), dock)
        dock.forEach { assertTrue(it.isNotBlank()) }
        assertEquals(emptyList<String>(), BoardFirstHome.dock(emptyMap(), installed))
    }

    @Test
    fun sameAppNeverTwiceInTheDock() {
        val shared = mapOf(
            BoardFirstHome.Role.MESSAGES to listOf("app.chrome", "app.messages"),
            BoardFirstHome.Role.BROWSER to listOf("app.chrome")
        )
        val dock = BoardFirstHome.dock(shared, installed)
        assertEquals(dock.distinct(), dock)
        assertEquals(listOf("app.chrome"), dock)
    }

    @Test
    fun allAppsPlanPlacesEveryAppExactlyOnce() {
        val plan = BoardFirstHome.plan(roles, common, installed, BoardFirstHome.Apps.ALL, 20)
        assertEquals(commonPicks, plan.home.take(commonPicks.size))
        assertEquals(listOf("app.drive", "app.files"), plan.home.drop(commonPicks.size))
        val all = plan.dock + plan.home
        assertEquals(all.distinct(), all)
        assertEquals(installed.toSet(), all.toSet())
    }

    @Test
    fun drawerPlanKeepsOnlyCommonAppsWithinRoom() {
        val plan = BoardFirstHome.plan(roles, common, installed, BoardFirstHome.Apps.DRAWER, 20)
        assertEquals(commonPicks, plan.home)
        val small = BoardFirstHome.plan(roles, common, installed, BoardFirstHome.Apps.DRAWER, 3)
        assertEquals(listOf("app.clock", "app.calendar", "app.contacts"), small.home)
        assertEquals(4, small.dock.size)
    }

    @Test
    fun skipGivesTheSameValidDefaultHome() {
        val skipped = BoardFirstHome.plan(roles, common, installed, null, 20)
        assertEquals(BoardFirstHome.plan(roles, common, installed, BoardFirstHome.Apps.ALL, 20), skipped)
        assertTrue(BoardFirstHome.writes(BoardFirstHome.Choices()).isEmpty())
        val order = BoardFirstHome.order(skipped)
        assertEquals(skipped.home.size, order.size)
        order.forEach { assertTrue(it.startsWith("a:")) }
        assertEquals("a:app.clock", order.first())
    }

    @Test
    fun existingLayoutIsNeverTouched() {
        assertTrue(BoardFirstHome.opensAtStart(emptyMap<String, Any?>()))
        assertTrue(BoardFirstHome.opensAtStart(mapOf<String, Any?>("theme" to "classic", "set:gridRows" to 5)))
        BoardFirstHome.layoutKeys().forEach { key ->
            val saved = mapOf<String, Any?>(key to "")
            assertTrue(key, BoardFirstHome.hasLayout(saved))
            assertFalse(key, BoardFirstHome.opensAtStart(saved))
        }
        assertEquals(listOf(BoardFirstHome.Screen.THEME, BoardFirstHome.Screen.SIZE), BoardFirstHome.screens(true))
        assertFalse(BoardFirstHome.screens(true).contains(BoardFirstHome.Screen.APPS))
    }

    @Test
    fun oldSavedFormLoadsUnchanged() {
        val old = mapOf<String, Any?>(
            "theme" to "classic", "night" to "off", "order" to "a:com.example.mail,f:Work",
            "folders" to "{\"Work\":[\"com.example.mail\"]}", "set:iconPack" to "Theme tiles",
            "set:icShape" to "theme", "set:icCache" to true, "set:gridRows" to 5
        )
        assertTrue(BoardFirstHome.hasLayout(old))
        assertFalse(BoardFirstHome.opensAtStart(old))
        assertTrue(BoardFirstHome.addsNew(old))
        val snap = BoardFirstHome.snapshot(old)
        assertEquals(setOf(BoardFirstHome.SIZE_KEY, BoardFirstHome.NEW_APPS_KEY), snap.keys)
        assertEquals(null, snap[BoardFirstHome.SIZE_KEY])
        assertEquals(120, BoardFirstHome.snapshot(mapOf<String, Any?>("set:homeIconSize" to 120))[BoardFirstHome.SIZE_KEY])
    }

    @Test
    fun writesOnlyWhatWasChosen() {
        assertEquals(mapOf<String, Any?>("set:homeIconSize" to 115), BoardFirstHome.writes(BoardFirstHome.Choices(size = BoardFirstHome.Size.LARGE)))
        assertEquals(mapOf<String, Any?>("set:newApps" to false), BoardFirstHome.writes(BoardFirstHome.Choices(apps = BoardFirstHome.Apps.DRAWER)))
        assertEquals(mapOf<String, Any?>("set:newApps" to true), BoardFirstHome.writes(BoardFirstHome.Choices(apps = BoardFirstHome.Apps.ALL)))
        assertTrue(BoardFirstHome.writes(BoardFirstHome.Choices(theme = "classic")).isEmpty())
    }

    @Test
    fun addIconsForNewAppsReadsTheToggle() {
        assertTrue(BoardFirstHome.addsNew(emptyMap<String, Any?>()))
        assertFalse(BoardFirstHome.addsNew(mapOf<String, Any?>("set:newApps" to false)))
        assertFalse(BoardFirstHome.addsNew(mapOf<String, Any?>("set:newApps" to "false")))
        assertTrue(BoardFirstHome.addsNew(mapOf<String, Any?>("set:newApps" to 3)))
    }

    @Test
    fun labelsKeysAndScreensExistOnce() {
        assertEquals("quickSetup", BoardFirstHome.ROW_KEY)
        assertEquals("Quick setup", BoardFirstHome.ROW_TITLE)
        assertEquals("set:homeIconSize", BoardFirstHome.SIZE_KEY)
        assertEquals("set:newApps", BoardFirstHome.NEW_APPS_KEY)
        assertNotEquals(BoardPageLayout.ROW_KEY, BoardFirstHome.ROW_KEY)
        assertEquals("Quick setup, 1 of 3", BoardFirstHome.title(0, 3))
        assertEquals("Quick setup, 2 of 2", BoardFirstHome.title(1, 2))
        val screens = BoardFirstHome.screens(false)
        assertEquals(3, screens.size)
        assertEquals(screens.distinct(), screens)
        val sizes = BoardFirstHome.Size.values().map { it.label }
        assertEquals(sizes.distinct(), sizes)
        BoardFirstHome.Size.values().forEach { assertTrue(it.percent in 50..150) }
        assertEquals(100, BoardFirstHome.Size.MEDIUM.percent)
        val apps = BoardFirstHome.Apps.values().map { it.label }
        assertEquals(apps.distinct(), apps)
        val keys = BoardFirstHome.layoutKeys()
        assertEquals(keys.distinct(), keys)
        listOf("order", "pins", "folders", BoardFlow.KEY, BoardPageLayout.SAVED_KEY).forEach { k ->
            assertEquals(k, 1, keys.count { it == k })
        }
    }
}

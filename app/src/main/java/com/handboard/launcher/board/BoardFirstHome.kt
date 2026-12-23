package com.handboard.launcher.board

/** Quick setup: a finished first home and short choices. Pure; no Android imports. */
object BoardFirstHome {
    const val ROW_KEY = "quickSetup"
    const val ROW_TITLE = "Quick setup"
    const val SIZE_KEY = "set:homeIconSize"
    const val NEW_APPS_KEY = "set:newApps"

    /** Dock roles, in dock order. */
    enum class Role { PHONE, MESSAGES, BROWSER, CAMERA }
    enum class Screen(val heading: String) { THEME("Theme"), SIZE("Icon size"), APPS("Apps on home") }
    enum class Size(val label: String, val percent: Int) { SMALL("Small icons", 85), MEDIUM("Medium icons", 100), LARGE("Large icons", 115) }
    enum class Apps(val label: String) { ALL("All apps on home"), DRAWER("Apps in the drawer") }

    /** null = not chosen, nothing written. */
    data class Choices(val theme: String? = null, val size: Size? = null, val apps: Apps? = null)
    data class Plan(val dock: List<String>, val home: List<String>)

    /** Every saved key that holds a user's home layout. */
    fun layoutKeys(): List<String> =
        (listOf("order", "pins", "folders", BoardFlow.KEY, BoardPageLayout.SAVED_KEY) +
            BoardPostureState.PostureType.values().map { BoardPostureState.keyFor(it) }).distinct()

    /** Any layout key saved, even empty, is a layout. */
    fun hasLayout(all: Map<String, *>): Boolean = layoutKeys().any { all[it] != null }
    fun opensAtStart(all: Map<String, *>): Boolean = !hasLayout(all)
    fun screens(hasLayout: Boolean): List<Screen> =
        if (hasLayout) listOf(Screen.THEME, Screen.SIZE) else Screen.values().toList()
    fun title(index: Int, count: Int): String = "Quick setup, ${index + 1} of $count"

    /** First installed candidate per role; a missing role leaves no hole; no app twice. */
    fun dock(roles: Map<Role, List<String>>, installed: Collection<String>): List<String> {
        val out = ArrayList<String>()
        for (r in Role.values()) {
            val p = roles[r].orEmpty().firstOrNull { it in installed && it !in out } ?: continue
            out.add(p)
        }
        return out
    }

    /** apps null = the default (ALL). Common apps first, at most room of them. */
    fun plan(roles: Map<Role, List<String>>, common: List<List<String>>, installed: List<String>, apps: Apps?, room: Int): Plan {
        val dock = dock(roles, installed)
        val picks = ArrayList<String>()
        for (c in common) {
            if (picks.size >= room) break
            val p = c.firstOrNull { it in installed && it !in dock && it !in picks } ?: continue
            picks.add(p)
        }
        val home = if (apps == Apps.DRAWER) picks.toList()
            else picks + installed.distinct().filter { it !in dock && it !in picks }
        return Plan(dock, home)
    }

    fun order(plan: Plan): List<String> = plan.home.map { "a:$it" }

    /** Only what was chosen; the theme goes through setTheme, not here. */
    fun writes(c: Choices): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        c.size?.let { out[SIZE_KEY] = it.percent }
        c.apps?.let { out[NEW_APPS_KEY] = it == Apps.ALL }
        return out
    }

    /** Values to put back on Skip; null = remove the key. */
    fun snapshot(all: Map<String, *>): Map<String, Any?> =
        mapOf(SIZE_KEY to all[SIZE_KEY], NEW_APPS_KEY to all[NEW_APPS_KEY])

    /** "Add icons for new apps"; default on. */
    fun addsNew(all: Map<String, *>): Boolean = BoardDockRules.flag(all[NEW_APPS_KEY], true)
}

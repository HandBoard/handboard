package com.handboard.launcher.board

/** A folder as it was before it was tidied. */
data class FolderState(val name: String, val apps: List<String>)

/** One tidy that can be undone; tilePosition is an index in the home order. */
data class TidyAction(
    val folderId: String,
    val previousState: FolderState,
    val tilePosition: Int,
    val tileApp: String
)

/** Folder rules and the in-memory list of tidies that can be undone. */
object BoardFolders {
    const val MIN_APPS = 2

    /** Returns true if the folder should stay open with the given number of apps. */
    fun staysFolder(appCount: Int): Boolean = appCount >= MIN_APPS

    /** Replaces the folder token in the order list with the single app token. */
    fun reorder(order: List<String>, folderName: String, appPkg: String): List<String> {
        val folderToken = "f:$folderName"
        val appToken = "a:$appPkg"
        return order.mapIndexed { _, token -> if (token == folderToken) appToken else token }
    }

    /** Most tidies that can be undone. */
    const val MAX_UNDO = 20

    private val groups = LinkedHashMap<String, List<String>>()
    private var tokens: List<String> = emptyList()
    private var gone: Set<String> = emptySet()
    private val actions = ArrayList<TidyAction>()

    /** Takes the current home; notShown = uninstalled, hidden or pinned packages. Keeps the undo list. */
    fun load(folders: Map<String, List<String>>, order: List<String>, notShown: Set<String> = emptySet()) {
        groups.clear()
        groups.putAll(folders)
        tokens = order.toList()
        gone = notShown
    }

    /** The folders to save. */
    fun folders(): Map<String, List<String>> = LinkedHashMap(groups)

    /** The home order to save. */
    fun order(): List<String> = tokens

    private fun shown(id: String): List<String> = groups[id].orEmpty().distinct().filter { it !in gone }

    /** True when the folder is down to one app and shows as a tile. */
    fun isAutoTidyPending(folderId: String): Boolean = shown(folderId).size == 1

    /** The tidies that can be undone, oldest first. */
    fun getTidyStack(): List<TidyAction> = actions.toList()

    /** Forgets all undo steps; the home is not changed. */
    fun clearTidyStack() { actions.clear() }

    /** Takes an app out of a folder; true when this turned the folder into a tile. */
    fun removeApp(folderId: String, pkg: String): Boolean {
        val before = groups[folderId] ?: return false
        if (pkg !in before) return false
        val wasFolder = staysFolder(shown(folderId).size)
        groups[folderId] = before.filter { it != pkg }
        val left = shown(folderId)
        if (!wasFolder || left.size != 1) return false
        val at = tokens.indexOf("f:" + folderId)
        val place = if (at >= 0) at else tokens.size
        tokens = reorder(tokens, folderId, left[0])
        actions.add(TidyAction(folderId, FolderState(folderId, before), place, left[0]))
        if (actions.size > MAX_UNDO) actions.removeAt(0)
        return true
    }

    /** Brings back the most recent tidied folder; false when there is none or its apps are now in other folders. */
    fun undoLastTidy(): Boolean {
        if (actions.isEmpty()) return false
        val action = actions.removeAt(actions.size - 1)
        val id = action.folderId
        val taken = groups.keys.filter { it != id && staysFolder(shown(it).size) }
            .flatMap { groups[it].orEmpty() }.toSet()
        val back = (action.previousState.apps + groups[id].orEmpty()).distinct().filter { it !in taken }
        if (!staysFolder(back.count { it !in gone })) return false
        val folderToken = "f:" + id
        val drop = back.map { "a:" + it }.toSet() + folderToken
        val tileAt = tokens.indexOf("a:" + action.tileApp)
        val at = (if (tileAt >= 0) tileAt else action.tilePosition).coerceIn(0, tokens.size)
        val head = tokens.take(at).filter { it !in drop }
        val tail = tokens.drop(at).filter { it !in drop }
        tokens = head + folderToken + tail
        groups[id] = back
        return true
    }
}

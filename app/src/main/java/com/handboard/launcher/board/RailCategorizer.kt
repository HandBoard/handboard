package com.handboard.launcher.board

/** Pure rules of the rail: the group of an app, user moves, and columns per window width. */
object RailCategorizer {
    /** Settings switch: an upward swipe on the home opens the rail. */
    const val SWITCH_KEY = "set:leafRailOn"
    /** Saved user moves, one "pkg<TAB>groupId" per line. */
    const val MOVES_KEY = "set:leafRailMoves"

    const val ALL = "all"
    const val COMMUNICATION = "communication"
    const val MEDIA = "media"
    const val GAMES = "games"
    const val TOOLS = "tools"
    const val OTHER = "other"

    /** Every group id in shown order; All is first. */
    val LEAF_IDS: List<String> = listOf(ALL, COMMUNICATION, MEDIA, GAMES, TOOLS, OTHER)

    // Same numbers as the platform app categories, kept here so the rules stay pure.
    const val CATEGORY_UNDEFINED = -1
    const val CATEGORY_GAME = 0
    const val CATEGORY_AUDIO = 1
    const val CATEGORY_VIDEO = 2
    const val CATEGORY_IMAGE = 3
    const val CATEGORY_SOCIAL = 4
    const val CATEGORY_NEWS = 5
    const val CATEGORY_MAPS = 6
    const val CATEGORY_PRODUCTIVITY = 7
    const val CATEGORY_ACCESSIBILITY = 8

    const val HINT_SMS = "sms"
    const val HINT_MAIL = "mail"
    const val HINT_CALL = "call"
    const val HINT_IMAGE = "image"
    const val HINT_AUDIO = "audio"
    const val HINT_VIDEO = "video"

    /** Shown name of a group id; an unknown id shows as Other. */
    fun nameOf(id: String): String = when (id) {
        ALL -> "All"
        COMMUNICATION -> "Communication"
        MEDIA -> "Media"
        GAMES -> "Games"
        TOOLS -> "Tools"
        else -> "Other"
    }

    /** The group the rules pick, ignoring user moves. Never All. */
    fun autoLeaf(app: RailApp): String {
        val h = app.hints
        val c = app.category
        return when {
            HINT_SMS in h || HINT_MAIL in h || HINT_CALL in h || c == CATEGORY_SOCIAL -> COMMUNICATION
            c == CATEGORY_GAME -> GAMES
            HINT_IMAGE in h || HINT_AUDIO in h || HINT_VIDEO in h -> MEDIA
            c == CATEGORY_AUDIO || c == CATEGORY_VIDEO || c == CATEGORY_IMAGE || c == CATEGORY_NEWS -> MEDIA
            c == CATEGORY_MAPS || c == CATEGORY_PRODUCTIVITY || c == CATEGORY_ACCESSIBILITY -> TOOLS
            else -> OTHER
        }
    }

    /** The group an app is shown in: the user's move when it names a real group, else the rules. */
    fun categoryOf(app: RailApp, moves: Map<String, String>): String {
        val moved = moves[app.pkg]
        return if (moved != null && moved != ALL && moved in LEAF_IDS) moved else autoLeaf(app)
    }

    /** Apps by group id, every group except All present, each package once (the first wins). */
    fun categorize(apps: List<RailApp>, moves: Map<String, String> = emptyMap()): Map<String, List<RailApp>> {
        val out = LinkedHashMap<String, MutableList<RailApp>>()
        for (id in LEAF_IDS) if (id != ALL) out[id] = ArrayList()
        for (app in unique(apps)) out.getValue(categoryOf(app, moves)).add(app)
        return out.mapValues { sorted(it.value) }
    }

    /** The rail: All first with every app, then each non-empty group in LEAF_IDS order. */
    fun leaves(apps: List<RailApp>, moves: Map<String, String> = emptyMap()): List<LeafGroup> {
        val result = ArrayList<LeafGroup>()
        result.add(LeafGroup(ALL, nameOf(ALL), sorted(unique(apps))))
        for ((id, list) in categorize(apps, moves)) {
            if (list.isNotEmpty()) result.add(LeafGroup(id, nameOf(id), list))
        }
        return result
    }

    /** Moves an app; moving to its automatic group forgets the move; All or an unknown id changes nothing. */
    fun move(moves: Map<String, String>, app: RailApp, leafId: String): Map<String, String> {
        if (leafId == ALL || leafId !in LEAF_IDS) return moves
        val next = LinkedHashMap(moves)
        if (leafId == autoLeaf(app)) next.remove(app.pkg) else next[app.pkg] = leafId
        return next
    }

    /** Reads saved moves; a missing or empty value (every older install) gives no moves. */
    fun parseMoves(saved: String?): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        if (saved.isNullOrEmpty()) return out
        for (line in saved.split("\n")) {
            val cut = line.indexOf('\t')
            if (cut > 0 && cut < line.length - 1) out[line.substring(0, cut)] = line.substring(cut + 1)
        }
        return out
    }

    /** Writes moves in the form parseMoves reads. */
    fun saveMoves(moves: Map<String, String>): String =
        moves.entries.joinToString("\n") { clean(it.key) + "\t" + clean(it.value) }

    /** Columns of groups for a window width in dp: 1 under 600, 2 under 840, else 3 or 4. */
    fun columns(widthDp: Int): Int = when {
        widthDp < 600 -> 1
        widthDp < 840 -> 2
        else -> (widthDp / 320).coerceIn(3, 4)
    }

    /** Size of one app cell in dp: larger from 840dp. */
    fun cellDp(widthDp: Int): Int = if (widthDp < 840) 72 else 96

    /** App cells per row inside one group. */
    fun cellsPerRow(groupWidthDp: Int, cellDp: Int): Int =
        (groupWidthDp / cellDp.coerceAtLeast(1)).coerceAtLeast(1)

    private fun unique(apps: List<RailApp>): List<RailApp> = apps.distinctBy { it.pkg }

    private fun sorted(apps: List<RailApp>): List<RailApp> =
        apps.sortedWith(compareBy<RailApp>({ it.label.lowercase() }, { it.pkg }))

    private fun clean(text: String): String = text.replace('\n', ' ').replace('\t', ' ')
}

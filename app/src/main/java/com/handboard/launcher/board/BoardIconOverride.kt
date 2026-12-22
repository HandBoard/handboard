package com.handboard.launcher.board

/** The icon somebody chose for one app: it wins over the icon pack, the pack wins over the theme's tile. Pure rules, no Android imports. */
object BoardIconOverride {
    /** One line per app: package, tab, name of the drawn icon. */
    const val KEY = "set:appIcons"

    private var own: Map<String, String> = emptyMap()

    /** Which icon is drawn: the own choice, else the pack's, else the theme tile. */
    fun resolve(pkg: String, ownIcon: String?, packIcon: String?, themeTile: String): String =
        if (!ownIcon.isNullOrEmpty()) ownIcon else if (!packIcon.isNullOrEmpty()) packIcon else themeTile

    /** Takes over the saved choices; names that are not in [known] are left out. */
    fun load(saved: String?, known: Set<String>) { own = parse(saved).filterValues { it in known } }

    /** The chosen icon of an app, or null. Allocation free: drawing asks for every tile. */
    fun chosen(pkg: String): String? = own[pkg]

    /** The saved text after choosing [icon] for [pkg]; an empty icon takes the choice back. */
    fun changed(saved: String?, pkg: String, icon: String): String {
        val m = LinkedHashMap(parse(saved)); if (icon.isEmpty()) m.remove(pkg) else m[pkg] = icon
        return m.entries.joinToString("\n") { "${it.key}\t${it.value}" }
    }

    fun parse(saved: String?): Map<String, String> =
        saved.orEmpty().split("\n").mapNotNull { l -> l.split("\t").takeIf { it.size == 2 && it.all { p -> p.isNotEmpty() } }?.let { it[0] to it[1] } }.toMap()
}

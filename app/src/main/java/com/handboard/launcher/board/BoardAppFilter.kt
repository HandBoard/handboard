package com.handboard.launcher.board

/** Pure reader of an icon pack's appfilter.xml: component to drawable name. */
object BoardAppFilter {
    private val comments = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val itemTag = Regex("<item\\s([^>]*?)/?>", RegexOption.IGNORE_CASE)
    private val attr = Regex("([A-Za-z_][A-Za-z0-9_.:-]*)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')")
    private val component = Regex("ComponentInfo\\{([^/{}\\s]+)/([^/{}\\s]+)\\}")
    private val drawableName = Regex("[A-Za-z0-9_.]+")

    /** Turns "ComponentInfo{pkg/cls}" into "pkg/cls"; a class starting with a dot gets the package; bad input gives null. */
    fun componentKey(raw: String): String? {
        val m = component.matchEntire(raw.trim()) ?: return null
        val pkg = m.groupValues[1]
        var cls = m.groupValues[2]
        if (cls.startsWith(".")) cls = pkg + cls
        return "$pkg/$cls"
    }

    /** Maps "pkg/cls" to a drawable name; skips malformed items and unknown tags; the first entry of a component wins. */
    fun parse(xml: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val clean = comments.replace(xml, "")
        for (m in itemTag.findAll(clean)) {
            var comp: String? = null
            var draw: String? = null
            for (a in attr.findAll(m.groupValues[1])) {
                val v = a.groups[3]?.value ?: a.groups[4]?.value ?: ""
                val keyName = a.groupValues[1].removePrefix("android:")
                when (keyName) {
                    "component" -> comp = v
                    "drawable" -> draw = v
                }
            }
            val key = componentKey(comp ?: continue) ?: continue
            val name = draw?.trim() ?: continue
            if (!drawableName.matches(name)) continue
            if (key !in out) out[key] = name
        }
        return out
    }

    /** Drawable name for an app: the exact component, else any entry of the same package, else null (theme tile). */
    fun drawableFor(map: Map<String, String>, pkg: String, cls: String?): String? {
        if (cls != null) {
            val full = if (cls.startsWith(".")) pkg + cls else cls
            map["$pkg/$full"]?.let { return it }
        }
        val prefix = "$pkg/"
        return map.entries.firstOrNull { it.key.startsWith(prefix) }?.value
    }

    /** Package to the drawable name of its first entry. */
    fun packageIndex(map: Map<String, String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for ((key, name) in map) {
            val pkg = key.substringBefore('/')
            if (pkg !in out) out[pkg] = name
        }
        return out
    }
}

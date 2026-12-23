package com.handboard.launcher.board

/** Home layout per posture: each posture keeps its own order and folders. Pure rules, no Android imports. */
object BoardPostureState {
    /** Small screen (phone or closed fold), open fold, tablet. */
    enum class PostureType { COVER, INNER, TABLET }

    /** One saved home: order tokens ("a:<pkg>" or "f:<name>") and the members of each folder by name. */
    data class PostureLayout(val order: List<String>, val folders: Map<String, List<String>>)

    /** Data for the posture switch: prefs to write, and the home to show next. */
    data class Switch(val writes: Map<String, String>, val live: PostureLayout)

    /** Smallest screen width in dp from which the tablet home is used. */
    const val TABLET_MIN_DP = 600

    /** Prefs key that remembers which posture the live home belongs to. */
    const val LAST_KEY = "set:layout_posture"

    /** Posture from the smallest screen width and the fold state. */
    fun postureFor(smallestWidthDp: Int, foldOpen: Boolean): PostureType = when {
        foldOpen -> PostureType.INNER
        smallestWidthDp >= TABLET_MIN_DP -> PostureType.TABLET
        else -> PostureType.COVER
    }

    /** Prefs key that holds the saved home of a posture. */
    fun keyFor(posture: PostureType): String = when (posture) {
        PostureType.COVER -> "set:layout_cover"
        PostureType.INNER -> "set:layout_inner"
        PostureType.TABLET -> "set:layout_tablet"
    }

    /** Spoken name of a posture. */
    fun label(posture: PostureType): String = when (posture) {
        PostureType.COVER -> "small screen"
        PostureType.INNER -> "open screen"
        PostureType.TABLET -> "tablet"
    }

    /** The posture named in a saved value, or null when unknown or missing. */
    fun parsePosture(saved: String?): PostureType? = PostureType.values().firstOrNull { it.name == saved }

    /** Text form of a home, one item per line. */
    fun encode(layout: PostureLayout): String {
        val lines = ArrayList<String>()
        for (token in layout.order) lines.add(clean(token))
        for ((name, apps) in layout.folders) {
            lines.add("g:" + clean(name))
            for (pkg in apps) lines.add("m:" + clean(name) + "\t" + clean(pkg))
        }
        return lines.joinToString("\n")
    }

    /** Reads the text form; null for a missing or empty value, meaning not saved yet. */
    fun decode(text: String?): PostureLayout? {
        if (text.isNullOrEmpty()) return null
        val order = ArrayList<String>()
        val folders = LinkedHashMap<String, MutableList<String>>()
        for (line in text.split("\n")) {
            when {
                line.startsWith("a:") || line.startsWith("f:") || line.startsWith("w:") || line.startsWith("s:") -> order.add(line)
                line.startsWith("g:") -> folders.getOrPut(line.substring(2)) { ArrayList() }
                line.startsWith("m:") -> {
                    val cut = line.indexOf('\t')
                    if (cut > 2) folders.getOrPut(line.substring(2, cut)) { ArrayList() }.add(line.substring(cut + 1))
                }
            }
        }
        return PostureLayout(order, folders)
    }

    /** Writes for the postures with no saved home yet: the current home is copied into each of them. */
    fun migrationWrites(saved: Map<String, String?>, live: PostureLayout): Map<String, String> {
        val text = encode(live)
        val writes = LinkedHashMap<String, String>()
        for (posture in PostureType.values()) {
            val key = keyFor(posture)
            if (saved[key].isNullOrEmpty()) writes[key] = text
        }
        return writes
    }

    /** Saves the home being left and loads the arriving one; a posture with no saved home gets a copy of the current home. */
    fun switchTo(saved: Map<String, String?>, from: PostureType, to: PostureType, live: PostureLayout): Switch {
        if (from == to) return Switch(emptyMap(), live)
        val writes = LinkedHashMap<String, String>()
        writes[keyFor(from)] = encode(live)
        val arriving = decode(saved[keyFor(to)])
        if (arriving == null) {
            writes[keyFor(to)] = encode(live)
            return Switch(writes, live)
        }
        return Switch(writes, arriving)
    }

    private fun clean(text: String): String = text.replace('\n', ' ').replace('\t', ' ')
}

package com.handboard.launcher.board

/** "Add to home screen" of other apps: what is saved, where it goes, what is kept. Pure rules, no Android imports. */
object BoardPinRequests {
    const val PREFIX = "s:"
    const val SHORTCUTS_KEY = "set:wPinSc"
    const val WIDGETS_KEY = "set:wPinReq"
    const val TITLE = "Pin to home screen"
    const val ADD_LABEL = "Add to home"
    const val CANCEL_LABEL = "Cancel"
    const val RENAME_LABEL = "Rename"
    const val REMOVE_LABEL = "Remove from home"

    enum class Kind { SHORTCUT, WIDGET }
    data class Allow(val shortcuts: Boolean = true, val widgets: Boolean = true)

    fun allow(all: Map<String, *>): Allow {
        val sc = all[SHORTCUTS_KEY]?.let { BoardDockRules.flag(it, true) } ?: true
        val wr = all[WIDGETS_KEY]?.let { BoardDockRules.flag(it, true) } ?: true
        return Allow(sc, wr)
    }

    fun allowed(allow: Allow, kind: Kind): Boolean = when (kind) {
        Kind.SHORTCUT -> allow.shortcuts
        Kind.WIDGET -> allow.widgets
    }

    fun escape(id: String): String {
        val sb = StringBuilder()
        for (b in id.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '.' || c == '_' || c == '-') {
                sb.append(c)
            } else {
                sb.append('%').append(String.format("%02X", b.toInt() and 0xFF))
            }
        }
        return sb.toString()
    }

    fun unescape(text: String): String? {
        val out = ArrayList<Byte>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '%') {
                if (i + 2 >= text.length) return null
                val hex = text.substring(i + 1, i + 3)
                try {
                    out.add(hex.toInt(16).toByte())
                } catch (e: NumberFormatException) {
                    return null
                }
                i += 3
            } else {
                if (c !in 'A'..'Z' && c !in 'a'..'z' && c !in '0'..'9' && c != '.' && c != '_' && c != '-') return null
                out.add(c.toByte())
                i++
            }
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    fun token(pkg: String, id: String): String = PREFIX + pkg + "/" + escape(id)

    data class Pinned(val pkg: String, val id: String)

    fun parse(token: String): Pinned? {
        if (!token.startsWith(PREFIX)) return null
        val slashIdx = token.indexOf('/')
        if (slashIdx <= PREFIX.length - 1) return null
        val pkg = token.substring(PREFIX.length, slashIdx)
        if (pkg.isEmpty()) return null
        val escapedId = token.substring(slashIdx + 1)
        if (escapedId.isEmpty()) return null
        val id = unescape(escapedId) ?: return null
        return Pinned(pkg, id)
    }

    fun <T> place(pages: List<List<T>>, item: T, key: (T) -> String, fits: (List<T>) -> Boolean): List<List<T>> {
        if (pages.any { it.any { it2 -> key(it2) == key(item) } }) return pages
        for ((i, p) in pages.withIndex()) {
            if (fits(p + listOf(item))) {
                val newPages = pages.toMutableList()
                newPages[i] = p + listOf(item)
                return newPages
            }
        }
        return pages + listOf(listOf(item))
    }

    fun <T> outcome(pages: List<List<T>>, item: T, add: Boolean, key: (T) -> String, fits: (List<T>) -> Boolean): List<List<T>> {
        return if (add) place(pages, item, key, fits) else pages
    }

    fun <T> pageOf(pages: List<List<T>>, k: String, key: (T) -> String): Int {
        for ((i, p) in pages.withIndex()) {
            if (p.any { key(it) == k }) return i
        }
        return -1
    }

    fun <T> remove(pages: List<List<T>>, k: String, key: (T) -> String): List<List<T>> {
        return pages.map { it.filter { it2 -> key(it2) != k } }
    }

    fun kept(tokens: List<String>, pinned: Set<String>?, installed: Set<String>): List<String> {
        if (pinned == null) return tokens
        return tokens.filter { t ->
            val p = parse(t)
            if (p == null) true
            else if (!pinned.contains(t)) p.pkg !in installed          // its app is there and says no: it is gone. Without the app nobody can tell, so it stays
            else true
        }
    }

    fun idsAfterRemove(tokens: List<String>, pkg: String, removed: String): List<String> {
        return tokens.mapNotNull { t ->
            val p = parse(t)
            if (p != null && p.pkg == pkg && t != removed) p.id else null
        }.distinct()
    }

    fun renamed(labels: Map<String, String>, token: String, name: String): Map<String, String> {
        val trimmed = name.trim()
        val newLabels = labels.toMutableMap()
        if (trimmed.isEmpty()) {
            newLabels.remove(token)
        } else {
            newLabels[token] = trimmed
        }
        return newLabels
    }

    fun label(labels: Map<String, String>, token: String, own: String): String {
        return labels[token]?.takeIf { it.isNotBlank() } ?: own
    }

    fun menuRows(): List<String> = listOf(RENAME_LABEL, REMOVE_LABEL)
}

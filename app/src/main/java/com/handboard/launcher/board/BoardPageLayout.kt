package com.handboard.launcher.board

/**
 * The home as pages of tokens ("a:<pkg>" or "f:<name>"). Pure rules, no Android imports.
 * The saved list keeps leaves of at most [LEAF_SIZE] tiles, empty ones too. A small screen shows one leaf per page and a wide
 * one shows two, so a page of the user is one leaf or a pair of leaves ([grouped]).
 */
object BoardPageLayout {
    const val ROW_KEY = "homePages"
    const val ROW_TITLE = "Pages"
    const val SAVED_KEY = "set:homePageList"
    const val LEAF_SIZE = 20
    private const val HEAD = "p1"

    /** Pages from the saved list, brought in line with [order]: gone tokens are dropped, new ones follow their neighbour. Nothing is lost. */
    fun pagesFromSaved(saved: String?, order: List<String>, perPage: Int): List<List<String>> = pagesFromSaved(saved, order, perPage) { it.size <= maxOf(1, perPage) }
    fun pagesFromSaved(saved: String?, order: List<String>, perPage: Int, fits: (List<String>) -> Boolean): List<List<String>> {
        val lines = saved.orEmpty().split("\n")
        if (lines[0] != HEAD || lines.size < 2) return fit(cut(order, perPage), fits)
        val left = HashMap<String, Int>()                        // two folders may share a name, so tokens are counted
        for (t in order) left[t] = (left[t] ?: 0) + 1
        val pages = lines.drop(1).map { line ->
            val page = ArrayList<String>()
            for (t in line.split("\t")) { val n = left[t] ?: 0; if (n > 0) { left[t] = n - 1; page.add(t) } }
            page
        }
        var before: String? = null
        for (t in order) {
            val n = left[t] ?: 0
            if (n > 0) {
                left[t] = n - 1
                val at = before?.let { b -> pages.indexOfFirst { b in it } } ?: 0
                if (before == null) pages[0].add(0, t) else pages[at.coerceAtLeast(0)].let { it.add(it.indexOf(before) + 1, t) }
            }
            before = t
        }
        return fit(pages, fits)
    }

    private fun cut(order: List<String>, perPage: Int): List<List<String>> =
        if (order.isEmpty()) listOf(emptyList()) else order.chunked(maxOf(1, perPage))

    /** No page holds more than [size]: what is too much goes to the next page, or to a new one when that is full. */
    fun <T> fit(pages: List<List<T>>, size: Int): List<List<T>> = fit(pages) { it.size <= maxOf(1, size) }

    /** The same with any rule for what a page holds. One tile alone always counts as fitting. */
    fun <T> fit(pages: List<List<T>>, fits: (List<T>) -> Boolean): List<List<T>> {
        val out = pages.map { it.toMutableList() }.toMutableList(); var i = 0
        while (i < out.size) {
            if (out[i].size > 1 && !fits(out[i])) {
                val extra = ArrayList<T>()
                while (out[i].size > 1 && !fits(out[i])) extra.add(0, out[i].removeAt(out[i].size - 1))
                if (i + 1 < out.size && fits(extra + out[i + 1])) out[i + 1].addAll(0, extra) else out.add(i + 1, extra.toMutableList())
            }
            i++
        }
        return out
    }

    fun encode(pages: List<List<String>>): String =
        pages.joinToString("") { p -> "\n" + p.joinToString("\t") { it.replace('\n', ' ').replace('\t', ' ') } }.let { HEAD + it }

    fun flatten(pages: List<List<String>>): List<String> = pages.flatten()

    /** Leaves put together to the pages the user sees: [per] leaves each, the last page filled up with empty ones. */
    fun grouped(leaves: List<List<String>>, per: Int): List<List<List<String>>> {
        val n = maxOf(1, per)
        return leaves.chunked(n).map { g -> g + List(n - g.size) { emptyList<String>() } }
    }

    fun addPage(pages: List<List<String>>): List<List<String>> = pages + listOf(emptyList())

    fun moveUp(pages: List<List<String>>, index: Int): List<List<String>> = swap(pages, index, index - 1)
    fun moveDown(pages: List<List<String>>, index: Int): List<List<String>> = swap(pages, index, index + 1)

    fun <T> swap(pages: List<T>, a: Int, b: Int): List<T> {
        if (a !in pages.indices || b !in pages.indices) return pages
        val out = pages.toMutableList(); val t = out[a]; out[a] = out[b]; out[b] = t
        return out
    }

    /** Only an empty page can go, and never the last one that is left. */
    fun canDelete(pages: List<List<String>>, index: Int): Boolean = pages.size > 1 && index in pages.indices && pages[index].isEmpty()
    fun delete(pages: List<List<String>>, index: Int): List<List<String>> = if (canDelete(pages, index)) pages.filterIndexed { i, _ -> i != index } else pages
    fun undoDelete(pages: List<List<String>>, index: Int): List<List<String>> =
        pages.toMutableList().apply { add(index.coerceIn(0, size), emptyList()) }

    fun defaultAfterMove(default: Int, from: Int, to: Int): Int = when {
        default == from -> to
        default in (from + 1)..to -> default - 1
        default in to until from -> default + 1
        else -> default
    }
    fun defaultAfterDelete(default: Int, deleted: Int): Int = if (deleted < default || deleted == default && default > 0) default - 1 else default
    fun defaultAfterInsert(default: Int, inserted: Int): Int = if (default >= inserted) default + 1 else default
    fun clampDefault(default: Int, count: Int): Int = if (count <= 0) 0 else default.coerceIn(0, count - 1)

    fun rowLabel(index: Int): String = "Page " + (index + 1)
}

package com.handboard.launcher.board

import java.util.Locale

/** How search results are ordered. Pure rules, no Android imports. */
object BoardSearchRank {
    const val EXACT = 0
    const val PREFIX = 1
    const val WORD = 2
    const val CONTAINS = 3
    const val TYPO = 4

    private val GAPS = Regex("[\\s\\-_.,:&/()]+")

    /** How well [label] fits [query], best first, or null when it does not. */
    fun tier(query: String, label: String): Int? {
        val q = query.trim().lowercase(Locale.ROOT); val l = label.trim().lowercase(Locale.ROOT)
        if (q.isEmpty() || l.isEmpty()) return null
        if (l == q) return EXACT
        if (l.startsWith(q)) return PREFIX
        val words = l.split(GAPS).filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) return WORD
        if (q in l) return CONTAINS
        if (q.length < 4) return null                           // too short to guess what was meant
        val slips = if (q.length < 7) 1 else 2
        return if ((words + l).any { w -> (q.length - 1..q.length + 1).any { n -> n <= w.length && slipsBetween(q, w.take(n)) <= slips } }) TYPO else null
    }

    /** The items that fit, best first; equal ones keep their order. */
    fun <T> rank(query: String, items: List<T>, label: (T) -> String): List<T> =
        items.mapNotNull { i -> tier(query, label(i))?.let { it to i } }.sortedBy { it.first }.map { it.second }

    /** Wrong, missing, extra or swapped letters between two words. */
    fun slipsBetween(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            val same = if (a[i - 1] == b[j - 1]) 0 else 1
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + same)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
        return d[a.length][b.length]
    }
}

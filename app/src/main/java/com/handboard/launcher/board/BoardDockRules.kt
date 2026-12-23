package com.handboard.launcher.board

/** Show dock, Pages and Infinite scroll (Settings, Dock, Dock). Pure; no Android imports. */
object BoardDockRules {
    /** Saved key of "Show dock". */
    const val SHOW_KEY = "set:dockShow"
    /** Saved key of "Pages". */
    const val PAGES_KEY = "set:dockPages"
    /** Saved key of "Infinite scroll". */
    const val INFINITE_KEY = "set:dockInfinite"
    /** Fewest dock pages; also the value of anything unknown. */
    const val MIN_PAGES = 1
    /** Most dock pages. */
    const val MAX_PAGES = 5

    /** Parsed dock settings; the defaults are today's dock. */
    data class Setup(val shown: Boolean = true, val pages: Int = MIN_PAGES, val infinite: Boolean = false)

    /** Boolean, or "true"/"false" ignoring case and spaces; anything else gives fallback. */
    fun flag(saved: Any?, fallback: Boolean): Boolean = when (saved) {
        is Boolean -> saved
        is String -> when (saved.trim().lowercase()) { "true" -> true; "false" -> false; else -> fallback }
        else -> fallback
    }

    /** Page count from a Number or numeric String in MIN_PAGES..MAX_PAGES; anything else gives MIN_PAGES. */
    fun pages(saved: Any?): Int {
        val n = when (saved) { is Number -> saved.toInt(); is String -> saved.trim().toIntOrNull(); else -> null }
        return if (n != null && n in MIN_PAGES..MAX_PAGES) n else MIN_PAGES
    }

    /** All three saved values of the prefs map to one setup. */
    fun setup(all: Map<String, *>): Setup =
        Setup(flag(all[SHOW_KEY], true), pages(all[PAGES_KEY]), flag(all[INFINITE_KEY], false))

    /** True when the setup draws exactly today's dock. */
    fun isDefault(setup: Setup): Boolean = setup == Setup()

    /** A page index kept inside 0 until pages. */
    fun clampPage(page: Int, pages: Int): Int = page.coerceIn(0, maxOf(pages, 1) - 1)

    /** Page after turning by `by`; wraps when infinite, else stops at the ends; one page gives 0. */
    fun turn(page: Int, by: Int, pages: Int, infinite: Boolean): Int {
        if (pages <= 1) return 0
        val to = page + by
        return if (infinite) ((to % pages) + pages) % pages else to.coerceIn(0, pages - 1)
    }

    /** Page after a tap on the dots: next page; on the last page back one unless infinite (then the first). */
    fun tapTurn(page: Int, pages: Int, infinite: Boolean): Int {
        if (pages <= 1) return 0
        val p = clampPage(page, pages)
        return if (infinite || p < pages - 1) turn(p, 1, pages, infinite) else p - 1
    }

    /** Indices of the pins shown on this page; empty when nothing is there. */
    fun slice(count: Int, perPage: Int, page: Int): IntRange {
        if (perPage <= 0 || page < 0) return IntRange.EMPTY
        val start = page * perPage
        return if (start >= count) IntRange.EMPTY else start until minOf(count, start + perPage)
    }

    /** The page dots show only with more than one page. */
    fun showsIndicator(pages: Int): Boolean = pages > 1

    /** Accessibility text of the page dots. */
    fun pageLabel(page: Int, pages: Int): String = "Dock page ${page + 1} of $pages"

    /** Spring target of the dock slide: 0 = in place, 1 = fully out of view. */
    fun slide(shown: Boolean): Float = if (shown) 0f else 1f
}

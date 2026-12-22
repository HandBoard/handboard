package com.handboard.launcher.board

/** Which category tab of the app drawer an app belongs to. Pure rules, no Android imports. */
object BoardDrawerCategories {
    /** Own choices, one line per app: package, tab, category. */
    const val KEY = "set:drawerCategoryOverrides"
    const val ALL_APPS = "All apps"
    const val COMMUNICATION = "Communication"
    const val INTERNET = "Internet"
    const val MEDIA = "Media"
    const val GAMES = "Games"
    const val TOOLS = "Tools"
    const val SHOPPING = "Shopping"
    const val OTHER = "Other"
    private val ORDER = listOf(COMMUNICATION, INTERNET, MEDIA, GAMES, TOOLS, SHOPPING, OTHER)

    /** Words in package names, tried in this order. Many apps do not tell the system what they are. */
    private val WORDS = listOf(
        COMMUNICATION to listOf("messag", "dialer", "contacts", "telecom", "whatsapp", "telegram", "signal", "chat", "mms", ".sms", "gmail", "email", ".mail", "outlook", "skype", "viber", "discord", "slack", "teams", "zoom", "meetings", "tachyon", ".gm"),
        SHOPPING to listOf("shopping", "amazon.mshop", "ebay", "etsy", "aliexpress", "walmart", "target.", "vending", "wallet", "paypal"),
        MEDIA to listOf("youtube", "music", "spotify", "photos", "gallery", "video", "netflix", "hulu", "disney", "podcast", "audible", "camera", "player", "vlc", "plex", "twitch", "soundcloud", "recorder", "kindle", "books"),
        INTERNET to listOf("chrome", "browser", "firefox", "opera", "brave", "edge", "duckduckgo", "maps", "news", "reddit", "twitter", "facebook", "instagram", "tiktok", "linkedin", "quicksearchbox", "weather", "translate"),
        TOOLS to listOf("settings", "calculator", "deskclock", "clock", "calendar", "files", "documents", "drive", "docs", "sheets", "notes", "keep", "safety", "authenticator", "backup", "scanner", "flashlight", "office")
    )

    fun defaultCategory(): String = OTHER
    fun systemCategories(): List<String> = ORDER
    fun allAppsTab(): String = ALL_APPS

    /** The category the system gives an app (ApplicationInfo.category), or null when that says nothing useful. */
    fun fromSystem(category: Int): String? = when (category) {
        0 -> GAMES
        1, 2, 3 -> MEDIA
        4 -> COMMUNICATION
        5, 6 -> INTERNET
        7, 8 -> TOOLS
        else -> null
    }

    /** What an app is without an own choice: a game stays a game, then the name decides, then the system. */
    fun guess(pkg: String, systemCategory: Int): String {
        if (systemCategory == 0) return GAMES
        val p = pkg.lowercase()
        return WORDS.firstOrNull { (_, words) -> words.any { w -> if (w == ".gm") p.endsWith(w) else w in p } }?.first ?: fromSystem(systemCategory) ?: OTHER
    }

    /** The own choice for [pkg] when there is a valid one, else [systemCategory]. */
    fun getCategory(pkg: String, systemCategory: String, overrides: Map<String, String>): String =
        overrides[pkg]?.takeIf { it in ORDER } ?: systemCategory.takeIf { it in ORDER } ?: OTHER

    /** The tabs to show: All apps, then every category that has an app. */
    fun getActiveCategories(categories: List<String>, appCategories: Map<String, String>): List<String> =
        listOf(ALL_APPS) + categories.filter { it in appCategories.values }

    fun parseOverrides(saved: String?): Map<String, String> =
        saved.orEmpty().split("\n").mapNotNull { l -> l.split("\t").takeIf { it.size == 2 && it[0].isNotEmpty() && it[1] in ORDER }?.let { it[0] to it[1] } }.toMap()

    fun saveOverrides(overrides: Map<String, String>): String = overrides.entries.joinToString("\n") { "${it.key}\t${it.value}" }
}

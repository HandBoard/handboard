package com.handboard.launcher.board

/** One app as the rail sorts it: package, label, store category and the intent hints it answers. */
data class RailApp(
    val pkg: String,
    val label: String,
    val category: Int,
    val hints: Set<String>
)

/** One group in the rail: an id, a shown name and its apps, sorted by label. */
data class LeafGroup(
    val id: String,
    val name: String,
    val apps: List<RailApp>
)

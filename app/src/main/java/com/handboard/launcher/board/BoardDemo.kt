package com.handboard.launcher.board

/** Demo home data, ported from the prototype (launcher.js PAGES/PINNED/RECENT, home.js BADGES). */
object BoardDemo {

    data class Placed(val name: String, val col: Int, val row: Int)
    data class Widget(val type: String, val col: Int, val row: Int, val cols: Int, val rows: Int)
    data class Page(val apps: List<Placed>, val widgets: List<Widget>)

    private fun p(s: String): Placed {
        val (name, cell) = s.split(":")
        val (c, r) = cell.split(",")
        return Placed(name, c.toInt(), r.toInt())
    }

    val PAGES: List<Page> = listOf(
        Page(
            listOf("Mail:0,0", "Calendar:1,0", "Notes:2,0", "Files:3,0", "Maps:0,1", "Transit:1,1",
                "Wallet:2,1", "Tasks:3,1", "Music:0,2", "Podcasts:1,2", "Reader:2,2", "Health:3,2",
                "Home:2,3", "Garden:3,3", "Settings:2,4", "Recorder:3,4").map { p(it) },
            listOf(Widget("weather", 0, 3, 2, 2))
        ),
        Page(
            listOf("Sketch:2,0", "Authenticator:3,0", "Travel:2,1", "Bank:3,1", "Chat:0,2",
                "Translate:1,2", "Recipes:2,2", "Video:3,2").map { p(it) },
            listOf(Widget("photo", 0, 0, 2, 2), Widget("tomorrow", 0, 3, 4, 2))
        ),
        Page(
            listOf("Photos:0,0", "Books:1,0", "Stocks:2,0", "Calculator:3,0", "Weather:2,1",
                "Camera:3,1", "Contacts:0,2", "Library:1,2", "Dictionary:2,2", "Drawing:3,2",
                "Radio:2,3", "Tickets:3,3", "Lights:2,4", "Walks:3,4").map { p(it) },
            listOf(Widget("battery", 0, 1, 2, 1), Widget("tasks", 0, 3, 2, 2))
        ),
        Page(
            listOf("Alarm:0,0", "Scanner:1,0", "Voice:2,0", "Compass:3,0", "Budget:0,1",
                "Groceries:1,1", "Market:2,1", "Sleep:3,1", "Tides:0,2", "Timer:1,2", "Clock:2,2").map { p(it) },
            listOf(Widget("photo", 0, 3, 4, 2))
        ),
    )

    val PINNED = listOf("Phone", "Messages", "Browser", "Camera", "Mail", "Notes", "Files")
    val RECENT = listOf("Reader", "Travel", "Sketch")
    val BADGES = mapOf("Mail" to 3, "Messages" to 12, "Phone" to 1, "Calendar" to 1, "Chat" to 2, "Tasks" to 4)
}

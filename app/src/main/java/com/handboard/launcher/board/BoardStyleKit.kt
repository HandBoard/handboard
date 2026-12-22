package com.handboard.launcher.board

/** How a frame around a panel is drawn. CURRENT is the drawing the app has today. */
enum class KitFrame { CURRENT, FRAMED }

/** How a panel title bar is drawn. */
enum class KitTitleBar { CURRENT, STRIPED }

/** How a button is drawn. */
enum class KitButton { CURRENT, SQUARE }

/** How raised edges and shine are drawn. */
enum class KitBevel { CURRENT, NONE, GLOSS, RAISED, GLASS }

/** How the wallpaper is drawn. */
enum class KitWallpaper { CURRENT, CHECKER, STRIPES, GLOW }

/** How app icons are drawn. */
enum class KitIcon { CURRENT, DITHER_1BIT, GLOSS }

/** How a kit is drawn as a whole: today's drawing, hard black frames, raised 3D edges, glossy and rounded, or dark glass. */
enum class KitLook { CURRENT, HARD, RAISED, GLOSS, GLASS }

/** One palette, ARGB ints. shade is for dither patterns only, never for text. */
data class KitPalette(
    val paper: Int,
    val ink: Int,
    val shade: Int,
    val muted: Int,
    val panel: Int,
    val panelInk: Int
)

/** A style kit: palette and treatments of one theme. A null palette means the theme's own colours. */
data class BoardStyleKit(
    val id: String,
    val name: String,
    val day: KitPalette?,
    val night: KitPalette?,
    val frame: KitFrame,
    val titleBar: KitTitleBar,
    val button: KitButton,
    val bevel: KitBevel,
    val wallpaper: KitWallpaper,
    val icon: KitIcon
) {
    /** The day or the night palette. */
    fun palette(night: Boolean): KitPalette? = if (night) this.night else day
}

/** All style kits. */
object BoardStyleKits {
    /** Id of the Greybox kit. */
    const val GREYBOX_ID = "greybox"

    /** Id of the Pinstripe kit. */
    const val PINSTRIPE_ID = "pinstripe"

    /** Id of the Glassphone kit. */
    const val GLASSPHONE_ID = "glassphone"

    /** Id of the Teal Desk kit. */
    const val TEAL_DESK_ID = "tealdesk"

    /** The kit of every theme that has none: the drawing the app has today. */
    val DEFAULT = BoardStyleKit(
        "default", "Default", null, null,
        KitFrame.CURRENT, KitTitleBar.CURRENT, KitButton.CURRENT,
        KitBevel.CURRENT, KitWallpaper.CURRENT, KitIcon.CURRENT
    )

    /** Two-colour kit: black and white, dithered grey for patterns. */
    val GREYBOX = BoardStyleKit(
        GREYBOX_ID, "Greybox",
        KitPalette(
            0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF808080.toInt(),
            0xFF404040.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt()
        ),
        KitPalette(
            0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF808080.toInt(),
            0xFFC0C0C0.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt()
        ),
        KitFrame.FRAMED, KitTitleBar.STRIPED, KitButton.SQUARE,
        KitBevel.NONE, KitWallpaper.CHECKER, KitIcon.DITHER_1BIT
    )

    /** Glossy kit: cool light surfaces with fine stripes by day, deep slate by night. */
    val PINSTRIPE = BoardStyleKit(
        PINSTRIPE_ID, "Pinstripe",
        KitPalette(
            0xFFF2F4F7.toInt(), 0xFF1A1C20.toInt(), 0xFFD6DCE4.toInt(),
            0xFF4A505A.toInt(), 0xFFE3E8EF.toInt(), 0xFF1A1C20.toInt()
        ),
        KitPalette(
            0xFF1C1F24.toInt(), 0xFFEEF1F5.toInt(), 0xFF2C3138.toInt(),
            0xFFB4BCC8.toInt(), 0xFF2A2F36.toInt(), 0xFFEEF1F5.toInt()
        ),
        KitFrame.FRAMED, KitTitleBar.STRIPED, KitButton.SQUARE,
        KitBevel.GLOSS, KitWallpaper.STRIPES, KitIcon.GLOSS
    )

    /** Teal desk kit: raised and sunken edges, the Teal Desk theme's own colours by day and by night. */
    val TEAL_DESK = BoardStyleKit(
        TEAL_DESK_ID, "Teal Desk",
        KitPalette(
            0xFFD6D7D3.toInt(), 0xFF101414.toInt(), 0xFFA9ABA6.toInt(),
            0xFF4A4E4E.toInt(), 0xFFC8CAC5.toInt(), 0xFF101414.toInt()
        ),
        KitPalette(
            0xFF2B3033.toInt(), 0xFFEDEFF0.toInt(), 0xFF4A5358.toInt(),
            0xFFB4BCC0.toInt(), 0xFF3A4145.toInt(), 0xFFEDEFF0.toInt()
        ),
        KitFrame.FRAMED, KitTitleBar.CURRENT, KitButton.CURRENT,
        KitBevel.RAISED, KitWallpaper.CURRENT, KitIcon.CURRENT
    )

    /** Dark glass kit: shining tiles on a deep blue glow, a frosted dock, by day and darker by night. */
    val GLASSPHONE = BoardStyleKit(
        GLASSPHONE_ID, "Glassphone",
        KitPalette(
            0xFF20304A.toInt(), 0xFFF2F6FC.toInt(), 0xFF3F7CC0.toInt(),
            0xFFB4C3D8.toInt(), 0xFF2B3E5E.toInt(), 0xFFF2F6FC.toInt()
        ),
        KitPalette(
            0xFF121926.toInt(), 0xFFE6ECF5.toInt(), 0xFF1E3F66.toInt(),
            0xFFA5B3C7.toInt(), 0xFF1B2638.toInt(), 0xFFE6ECF5.toInt()
        ),
        KitFrame.FRAMED, KitTitleBar.CURRENT, KitButton.CURRENT,
        KitBevel.GLASS, KitWallpaper.GLOW, KitIcon.GLOSS
    )

    /** Which drawing a kit gets (BoardKitArt). Its edges decide; a framed kit without raised edges or shine is drawn hard. */
    fun lookOf(kit: BoardStyleKit): KitLook = when {
        kit.bevel == KitBevel.RAISED -> KitLook.RAISED
        kit.bevel == KitBevel.GLOSS -> KitLook.GLOSS
        kit.bevel == KitBevel.GLASS -> KitLook.GLASS
        kit.frame == KitFrame.FRAMED -> KitLook.HARD
        else -> KitLook.CURRENT
    }

    /** The registered kits (DEFAULT is not listed). */
    val all: List<BoardStyleKit> = listOf(GREYBOX, PINSTRIPE, TEAL_DESK, GLASSPHONE)

    /** The kit of a theme by its display name or its id; anything else gives DEFAULT. */
    fun forTheme(name: String): BoardStyleKit = all.firstOrNull { it.name == name || it.id == name } ?: DEFAULT
}

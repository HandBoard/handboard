package com.handboard.launcher.board

/** How a frame around a panel is drawn. CURRENT is the drawing the app has today. */
enum class KitFrame { CURRENT, FRAMED }

/** How a panel title bar is drawn. */
enum class KitTitleBar { CURRENT, STRIPED }

/** How a button is drawn. */
enum class KitButton { CURRENT, SQUARE }

/** How raised edges and shine are drawn. */
enum class KitBevel { CURRENT, NONE, GLOSS }

/** How the wallpaper is drawn. */
enum class KitWallpaper { CURRENT, CHECKER }

/** How app icons are drawn. */
enum class KitIcon { CURRENT, DITHER_1BIT }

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
        KitBevel.GLOSS, KitWallpaper.CHECKER, KitIcon.DITHER_1BIT
    )

    /** The registered kits (DEFAULT is not listed). */
    val all: List<BoardStyleKit> = listOf(GREYBOX, PINSTRIPE)

    /** The kit of a theme by its display name; any other name gives DEFAULT. */
    fun forTheme(name: String): BoardStyleKit = all.firstOrNull { it.name == name } ?: DEFAULT
}

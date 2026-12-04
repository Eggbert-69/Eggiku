package eu.kanade.domain.ui.model

// KMK -->
/** Eggiku: the filters on the theme picker */
enum class EggikuThemeMood {
    ALL,
    FAVORITES,
    NEW,
    COZY,
    BOLD,
    CALM,
    EGGIKU,
}

/** Themes added in the latest wave, shown under "New" (wave six) */
val NewAppThemes = setOf(
    AppTheme.MANGA_INK,
    AppTheme.DEEP_SEA,
    AppTheme.CLOUD_NINE,
    AppTheme.KITSUNE,
    AppTheme.GILDED_GLASS,
)

private val cozy = setOf(
    AppTheme.MOCHA, AppTheme.ESPRESSO, AppTheme.MATCHA_LATTE, AppTheme.RAMEN_NIGHT, AppTheme.CAMPFIRE,
    AppTheme.BUBBLE_TEA, AppTheme.COTTONCANDY, AppTheme.SAKURA_DRIFT, AppTheme.GRUVBOX, AppTheme.EVERFOREST,
    AppTheme.YOTSUBA, AppTheme.STRAWBERRY_DAIQUIRI, AppTheme.GOLDEN_HOUR, AppTheme.CATPPUCCIN, AppTheme.ROSE_PINE,
    AppTheme.LIBRARY_AT_MIDNIGHT, AppTheme.PARCHMENT_QUILL, AppTheme.AUTUMN_ORCHARD, AppTheme.DESERT_DUSK, AppTheme.PAPER_LANTERN,
    AppTheme.CLOUD_NINE,
)
private val bold = setOf(
    AppTheme.DOOM, AppTheme.MATRIX, AppTheme.CLOUDFLARE, AppTheme.DRACULA, AppTheme.THUNDERSTORM,
    AppTheme.POCKET_PIXEL, AppTheme.HOT_SAUCE, AppTheme.MIDNIGHT_ARCADE, AppTheme.GLIB_GLORB, AppTheme.AURORA,
    AppTheme.TAKO, AppTheme.INK_PAPER, AppTheme.YINYANG,
    AppTheme.OLD_ARCADE, AppTheme.DEEP_SPACE_STATION, AppTheme.VOLCANIC, AppTheme.CHERRY_COLA,
    AppTheme.MANGA_INK, AppTheme.KITSUNE, AppTheme.GILDED_GLASS,
)
private val calm = setOf(
    AppTheme.DEFAULT, AppTheme.MONET, AppTheme.NORD, AppTheme.TIDAL_WAVE, AppTheme.TEALTURQUOISE,
    AppTheme.LAVENDER, AppTheme.MIDNIGHT_DUSK, AppTheme.MONOCHROME, AppTheme.SAPPHIRE, AppTheme.TOKYO_NIGHT,
    AppTheme.KANAGAWA, AppTheme.ONE_DARK, AppTheme.SOLARIZED, AppTheme.FROSTBITE, AppTheme.GREEN_APPLE,
    AppTheme.CUSTOM, AppTheme.OXBLOOD, AppTheme.MIDNIGHT_VELVET, AppTheme.OBSIDIAN_JADE, AppTheme.GRAPHITE,
    AppTheme.SMOKED_AMETHYST,
    AppTheme.KOI_POND, AppTheme.RAINY_WINDOW, AppTheme.PORCELAIN, AppTheme.LIGHTHOUSE, AppTheme.SEA_GLASS,
    AppTheme.DEEP_SEA,
)
private val eggiku = setOf(
    AppTheme.SUNNY_SIDE_UP,
    AppTheme.DINO_EGG,
    AppTheme.EASTER_BASKET,
    AppTheme.GOLDEN_HOUR,
    AppTheme.GLIB_GLORB,
    AppTheme.HOT_SAUCE,
    AppTheme.MIDNIGHT_ARCADE,
    AppTheme.ESPRESSO,
    AppTheme.EGG_CARTON,
)

fun AppTheme.inMood(mood: EggikuThemeMood): Boolean = when (mood) {
    EggikuThemeMood.ALL -> true
    // The picker checks your hearts itself
    EggikuThemeMood.FAVORITES -> false
    EggikuThemeMood.NEW -> this in NewAppThemes
    EggikuThemeMood.COZY -> this in cozy
    EggikuThemeMood.BOLD -> this in bold
    EggikuThemeMood.CALM -> this in calm
    EggikuThemeMood.EGGIKU -> this in eggiku
}
// KMK <--

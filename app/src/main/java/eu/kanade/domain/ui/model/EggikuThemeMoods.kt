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
    MATTE,
}

/** Themes added in the latest wave, shown under "New" (the manga and manhwa themes, and the style exclusives) */
val NewAppThemes = MangaAppThemes + StyleAppThemes.keys

private val cozy = setOf(
    AppTheme.MATTE_OLIVE,
    AppTheme.MOCHA,
    AppTheme.ESPRESSO,
    AppTheme.SAKURA_DRIFT,
    AppTheme.EVERFOREST,
    AppTheme.GOLDEN_HOUR,
    AppTheme.PARCHMENT_QUILL,
)
private val bold = setOf(
    AppTheme.MATTE_BLACK, AppTheme.MATTE_RED,
    AppTheme.DOOM, AppTheme.MATRIX, AppTheme.DRACULA, AppTheme.THUNDERSTORM,
    AppTheme.MIDNIGHT_ARCADE, AppTheme.GLIB_GLORB,
    AppTheme.OLD_ARCADE, AppTheme.CHERRY_COLA,
    AppTheme.MANGA_INK, AppTheme.GILDED_GLASS,
) + ComicAppThemes + MangaAppThemes
private val calm = setOf(
    AppTheme.MATTE_GRAPHITE, AppTheme.MATTE_MOSS,
    AppTheme.DEFAULT, AppTheme.MONET, AppTheme.NORD,
    AppTheme.LAVENDER, AppTheme.MIDNIGHT_DUSK, AppTheme.MONOCHROME, AppTheme.TOKYO_NIGHT,
    AppTheme.FROSTBITE,
    AppTheme.CUSTOM, AppTheme.OBSIDIAN_JADE,
    AppTheme.RAINY_WINDOW,
    AppTheme.DEEP_SEA,
)
private val eggiku = setOf(
    AppTheme.SUNNY_SIDE_UP,
    AppTheme.DINO_EGG,
    AppTheme.EASTER_BASKET,
    AppTheme.GOLDEN_HOUR,
    AppTheme.GLIB_GLORB,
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
    EggikuThemeMood.MATTE -> isMatte
}
// KMK <--

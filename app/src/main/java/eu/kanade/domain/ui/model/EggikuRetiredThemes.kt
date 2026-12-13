package eu.kanade.domain.ui.model

// KMK -->
/**
 * Themes removed in the big theme cleanup, each pointing at the closest theme that stayed.
 * Anyone who had one of these picked is moved to its match on the next app start.
 */
object EggikuRetiredThemes {

    val replacements: Map<String, AppTheme> = mapOf(
        "CLOUDFLARE" to AppTheme.ESPRESSO,
        "GRUVBOX" to AppTheme.ESPRESSO,
        "RAMEN_NIGHT" to AppTheme.ESPRESSO,
        "CAMPFIRE" to AppTheme.ESPRESSO,
        "MIDNIGHT_VELVET" to AppTheme.MIDNIGHT_DUSK,
        "KOI_POND" to AppTheme.DEEP_SEA,
        "DEEP_SPACE_STATION" to AppTheme.TOKYO_NIGHT,
        "AUTUMN_ORCHARD" to AppTheme.MOCHA,
        "VOLCANIC" to AppTheme.ESPRESSO,
        "DESERT_DUSK" to AppTheme.MOCHA,
        "TAKO" to AppTheme.LAVENDER,
        "LIBRARY_AT_MIDNIGHT" to AppTheme.PARCHMENT_QUILL,
        "MATTE_TERRACOTTA" to AppTheme.MATTE_RED,
        "YINYANG" to AppTheme.MONOCHROME,
        "MATTE_WHITE" to AppTheme.MONOCHROME,
        "INK_PAPER" to AppTheme.MANGA_INK,
        "HOT_SAUCE" to AppTheme.CHERRY_COLA,
        "LIGHTHOUSE" to AppTheme.NORD,
        "PORCELAIN" to AppTheme.FROSTBITE,
        "MATTE_PAPER" to AppTheme.PARCHMENT_QUILL,
        "GRAPHITE" to AppTheme.MATTE_GRAPHITE,
        "GREEN_APPLE" to AppTheme.EVERFOREST,
        "MATCHA_LATTE" to AppTheme.MATTE_MOSS,
        "BUBBLE_TEA" to AppTheme.MOCHA,
        "ROSE_PINE" to AppTheme.DRACULA,
        "SMOKED_AMETHYST" to AppTheme.DRACULA,
        "KANAGAWA" to AppTheme.TOKYO_NIGHT,
        "SAPPHIRE" to AppTheme.NORD,
        "CATPPUCCIN" to AppTheme.LAVENDER,
        "TEALTURQUOISE" to AppTheme.DEEP_SEA,
        "STRAWBERRY_DAIQUIRI" to AppTheme.SAKURA_DRIFT,
        "YOTSUBA" to AppTheme.EGG_CARTON,
        "COTTONCANDY" to AppTheme.SAKURA_DRIFT,
        "OXBLOOD" to AppTheme.CHERRY_COLA,
        "PAPER_LANTERN" to AppTheme.CHERRY_COLA,
        "MATTE_CRIMSON" to AppTheme.MATTE_RED,
        "CLOUD_NINE" to AppTheme.FROSTBITE,
        "ONE_DARK" to AppTheme.TOKYO_NIGHT,
        "SOLARIZED" to AppTheme.NORD,
        "KITSUNE" to AppTheme.ESPRESSO,
        "MATTE_NAVY" to AppTheme.MATTE_GRAPHITE,
        "TIDAL_WAVE" to AppTheme.DEEP_SEA,
        "SEA_GLASS" to AppTheme.DEEP_SEA,
        "POCKET_PIXEL" to AppTheme.MATRIX,
        "AURORA" to AppTheme.NORD,
        "MATTE_CHALKBOARD" to AppTheme.MATTE_OLIVE,
    )

    /** The kept theme name for [name], or [name] itself when it was never retired */
    fun replace(name: String): String = replacements[name]?.name ?: name
}

/** The most themes Eggiku will offer in the picker. Retire one before adding past this. Style exclusives don't count. */
const val EGGIKU_THEME_CAP = 70
// KMK <--

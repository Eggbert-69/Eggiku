package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR

enum class AppTheme(val titleRes: StringResource?) {
    DEFAULT(MR.strings.label_default),
    MONET(MR.strings.theme_monet),

    // Kuukiyomi themes
    CUSTOM(KMR.strings.theme_custom),

    // Aniyomi themes
    COTTONCANDY(KMR.strings.theme_cottoncandy),
    MOCHA(KMR.strings.theme_mocha),

    CATPPUCCIN(MR.strings.theme_catppuccin),
    GREEN_APPLE(MR.strings.theme_greenapple),
    LAVENDER(MR.strings.theme_lavender),
    MIDNIGHT_DUSK(MR.strings.theme_midnightdusk),
    NORD(MR.strings.theme_nord),
    STRAWBERRY_DAIQUIRI(MR.strings.theme_strawberrydaiquiri),
    TAKO(MR.strings.theme_tako),
    TEALTURQUOISE(MR.strings.theme_tealturquoise),
    TIDAL_WAVE(MR.strings.theme_tidalwave),
    YINYANG(MR.strings.theme_yinyang),
    YOTSUBA(MR.strings.theme_yotsuba),
    MONOCHROME(MR.strings.theme_monochrome),

    // Aniyomi themes
    CLOUDFLARE(KMR.strings.theme_cloudflare),
    DOOM(KMR.strings.theme_doom),
    MATRIX(KMR.strings.theme_matrix),
    SAPPHIRE(KMR.strings.theme_sapphire),

    // KMK -->
    // Eggiku themes
    DRACULA(KMR.strings.theme_dracula),
    GRUVBOX(KMR.strings.theme_gruvbox),
    TOKYO_NIGHT(KMR.strings.theme_tokyonight),
    ROSE_PINE(KMR.strings.theme_rosepine),
    EVERFOREST(KMR.strings.theme_everforest),
    KANAGAWA(KMR.strings.theme_kanagawa),
    ONE_DARK(KMR.strings.theme_onedark),
    SOLARIZED(KMR.strings.theme_solarized),

    // Eggiku themes, wave two
    ESPRESSO(KMR.strings.theme_espresso),
    INK_PAPER(KMR.strings.theme_inkpaper),
    MATCHA_LATTE(KMR.strings.theme_matchalatte),
    RAMEN_NIGHT(KMR.strings.theme_ramennight),
    SAKURA_DRIFT(KMR.strings.theme_sakuradrift),
    AURORA(KMR.strings.theme_aurora),
    CAMPFIRE(KMR.strings.theme_campfire),
    BUBBLE_TEA(KMR.strings.theme_bubbletea),
    POCKET_PIXEL(KMR.strings.theme_pocketpixel),
    FROSTBITE(KMR.strings.theme_frostbite),
    THUNDERSTORM(KMR.strings.theme_thunderstorm),

    // Eggiku themes, wave three: darker and more refined
    OXBLOOD(KMR.strings.theme_oxblood),
    MIDNIGHT_VELVET(KMR.strings.theme_midnightvelvet),
    OBSIDIAN_JADE(KMR.strings.theme_obsidianjade),
    GRAPHITE(KMR.strings.theme_graphite),
    SMOKED_AMETHYST(KMR.strings.theme_smokedamethyst),

    // Eggiku themes, wave four: each with its own little touches (Theme effects)
    LIBRARY_AT_MIDNIGHT(KMR.strings.theme_libraryatmidnight),
    KOI_POND(KMR.strings.theme_koipond),
    OLD_ARCADE(KMR.strings.theme_oldarcade),
    RAINY_WINDOW(KMR.strings.theme_rainywindow),
    PARCHMENT_QUILL(KMR.strings.theme_parchmentquill),
    DEEP_SPACE_STATION(KMR.strings.theme_deepspacestation),
    AUTUMN_ORCHARD(KMR.strings.theme_autumnorchard),
    PORCELAIN(KMR.strings.theme_porcelain),
    VOLCANIC(KMR.strings.theme_volcanic),
    EGG_CARTON(KMR.strings.theme_eggcarton),
    DESERT_DUSK(KMR.strings.theme_desertdusk),
    LIGHTHOUSE(KMR.strings.theme_lighthouse),
    CHERRY_COLA(KMR.strings.theme_cherrycola),
    SEA_GLASS(KMR.strings.theme_seaglass),
    PAPER_LANTERN(KMR.strings.theme_paperlantern),

    // Eggiku themes, wave six
    MANGA_INK(KMR.strings.theme_mangaink),
    DEEP_SEA(KMR.strings.theme_deepsea),
    CLOUD_NINE(KMR.strings.theme_cloudnine),
    KITSUNE(KMR.strings.theme_kitsune),

    // Eggiku themes, wave seven
    GILDED_GLASS(KMR.strings.theme_gildedglass),

    // Eggiku matte themes: solid, flat surfaces with an optional texture, never glass
    MATTE_GRAPHITE(KMR.strings.theme_matte_graphite),
    MATTE_CHALKBOARD(KMR.strings.theme_matte_chalkboard),
    MATTE_TERRACOTTA(KMR.strings.theme_matte_terracotta),
    MATTE_MOSS(KMR.strings.theme_matte_moss),
    MATTE_PAPER(KMR.strings.theme_matte_paper),
    MATTE_BLACK(KMR.strings.theme_matte_black),
    MATTE_RED(KMR.strings.theme_matte_red),
    MATTE_CRIMSON(KMR.strings.theme_matte_crimson),
    MATTE_WHITE(KMR.strings.theme_matte_white),
    MATTE_NAVY(KMR.strings.theme_matte_navy),
    MATTE_OLIVE(KMR.strings.theme_matte_olive),

    // Eggiku Comic Universe: hero colours with a metal, satin or arcane finish
    WEB_SLINGER(KMR.strings.theme_cu_web_slinger),
    ARC_REACTOR(KMR.strings.theme_cu_arc_reactor),
    VIBRANIUM(KMR.strings.theme_cu_vibranium),
    MYSTIC_SANCTUM(KMR.strings.theme_cu_mystic_sanctum),
    SYMBIOSIS(KMR.strings.theme_cu_symbiosis),
    WEAPON_X(KMR.strings.theme_cu_weapon_x),
    CHAOS_HEX(KMR.strings.theme_cu_chaos_hex),
    LUNAR_VENGEANCE(KMR.strings.theme_cu_lunar_vengeance),
    GOTHAM_PROTOCOL(KMR.strings.theme_cu_gotham_protocol),
    SOLAR_SENTINEL(KMR.strings.theme_cu_solar_sentinel),
    AMAZONIAN_LEGACY(KMR.strings.theme_cu_amazonian_legacy),
    SPEED_FORCE(KMR.strings.theme_cu_speed_force),
    EMERALD_OATH(KMR.strings.theme_cu_emerald_oath),
    LAST_LAUGH(KMR.strings.theme_cu_last_laugh),
    BEAUTIFUL_CHAOS(KMR.strings.theme_cu_beautiful_chaos),
    AZARATH(KMR.strings.theme_cu_azarath),
    UNBREAKABLE(KMR.strings.theme_cu_unbreakable),
    VILTRUM_PRIME(KMR.strings.theme_cu_viltrum_prime),
    ATOMIC_BLOOM(KMR.strings.theme_cu_atomic_bloom),
    COALITION_SCOUT(KMR.strings.theme_cu_coalition_scout),
    WARBORN(KMR.strings.theme_cu_warborn),
    IMPERIAL_RUIN(KMR.strings.theme_cu_imperial_ruin),

    /** Hidden until unlocked: type "wyatt" in the settings search and launch the rocket */
    GLIB_GLORB(KMR.strings.theme_glibglorb),

    /** Hidden until unlocked: tap the version in About 7 times */
    SUNNY_SIDE_UP(KMR.strings.theme_sunnysideup),

    /** Hidden until unlocked: search "insert coin" in settings */
    MIDNIGHT_ARCADE(KMR.strings.theme_midnightarcade),

    /** Hidden until unlocked: read 7 days in a row */
    HOT_SAUCE(KMR.strings.theme_hotsauce),

    /** Hidden until unlocked: earn 50 achievements */
    GOLDEN_HOUR(KMR.strings.theme_goldenhour),

    /** Hidden until unlocked: search "rawr" in settings and hatch the egg */
    DINO_EGG(KMR.strings.theme_dinoegg),

    /** Hidden until unlocked: find all six golden eggs */
    EASTER_BASKET(KMR.strings.theme_easterbasket),
    // KMK <--

    // Deprecated
    DARK_BLUE(null),
    HOT_PINK(null),
    BLUE(null),

    // SY -->
    PURE_RED(null),
    // SY <--
}

// KMK -->
/** Eggiku matte themes: the glass look is off for these, and they can have a texture */
val MatteAppThemes = setOf(
    AppTheme.MATTE_GRAPHITE,
    AppTheme.MATTE_CHALKBOARD,
    AppTheme.MATTE_TERRACOTTA,
    AppTheme.MATTE_MOSS,
    AppTheme.MATTE_PAPER,
    AppTheme.MATTE_BLACK,
    AppTheme.MATTE_RED,
    AppTheme.MATTE_CRIMSON,
    AppTheme.MATTE_WHITE,
    AppTheme.MATTE_NAVY,
    AppTheme.MATTE_OLIVE,
)

val AppTheme.isMatte: Boolean get() = this in MatteAppThemes

/** Eggiku Comic Universe themes (Marvel, DC and Invincible inspired) */
val ComicAppThemes = setOf(
    AppTheme.WEB_SLINGER,
    AppTheme.ARC_REACTOR,
    AppTheme.VIBRANIUM,
    AppTheme.MYSTIC_SANCTUM,
    AppTheme.SYMBIOSIS,
    AppTheme.WEAPON_X,
    AppTheme.CHAOS_HEX,
    AppTheme.LUNAR_VENGEANCE,
    AppTheme.GOTHAM_PROTOCOL,
    AppTheme.SOLAR_SENTINEL,
    AppTheme.AMAZONIAN_LEGACY,
    AppTheme.SPEED_FORCE,
    AppTheme.EMERALD_OATH,
    AppTheme.LAST_LAUGH,
    AppTheme.BEAUTIFUL_CHAOS,
    AppTheme.AZARATH,
    AppTheme.UNBREAKABLE,
    AppTheme.VILTRUM_PRIME,
    AppTheme.ATOMIC_BLOOM,
    AppTheme.COALITION_SCOUT,
    AppTheme.WARBORN,
    AppTheme.IMPERIAL_RUIN,
)

/** Eggiku themes that stay out of the theme list until you find them */
val HiddenAppThemes = setOf(
    AppTheme.GLIB_GLORB,
    AppTheme.SUNNY_SIDE_UP,
    AppTheme.MIDNIGHT_ARCADE,
    AppTheme.HOT_SAUCE,
    AppTheme.GOLDEN_HOUR,
    AppTheme.DINO_EGG,
    AppTheme.EASTER_BASKET,
    // Earned by reading (see EarnedAppThemes)
    AppTheme.VOLCANIC,
    AppTheme.OLD_ARCADE,
    AppTheme.DEEP_SPACE_STATION,
    AppTheme.PAPER_LANTERN,
)

/** The original secret themes, for the find-them-all achievement */
val SecretHuntThemes = setOf(
    AppTheme.GLIB_GLORB,
    AppTheme.SUNNY_SIDE_UP,
    AppTheme.MIDNIGHT_ARCADE,
    AppTheme.HOT_SAUCE,
    AppTheme.GOLDEN_HOUR,
    AppTheme.DINO_EGG,
    AppTheme.EASTER_BASKET,
)

/**
 * Hidden themes you earn by reading rather than find. "Show all themes" (Appearance) reveals these
 * without earning them; the secret ones still have to be found.
 */
val EarnedAppThemes = setOf(
    AppTheme.HOT_SAUCE,
    AppTheme.GOLDEN_HOUR,
    AppTheme.VOLCANIC,
    AppTheme.OLD_ARCADE,
    AppTheme.DEEP_SPACE_STATION,
    AppTheme.PAPER_LANTERN,
)
// KMK <--

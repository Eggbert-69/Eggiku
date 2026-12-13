package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui

// KMK -->
// Eggiku keeps at most EGGIKU_THEME_CAP (70) pickable themes. Retire one before adding past it
// (EggikuThemeCapTest checks this). Retired names go in EggikuRetiredThemes so people get moved.
// KMK <--
enum class AppTheme(val titleRes: StringResource?) {
    DEFAULT(MR.strings.label_default),
    MONET(MR.strings.theme_monet),

    // Kuukiyomi themes
    CUSTOM(KMR.strings.theme_custom),

    // Aniyomi themes
    MOCHA(KMR.strings.theme_mocha),

    LAVENDER(MR.strings.theme_lavender),
    MIDNIGHT_DUSK(MR.strings.theme_midnightdusk),
    NORD(MR.strings.theme_nord),
    MONOCHROME(MR.strings.theme_monochrome),

    // Aniyomi themes
    DOOM(KMR.strings.theme_doom),
    MATRIX(KMR.strings.theme_matrix),

    // KMK -->
    // Eggiku themes
    DRACULA(KMR.strings.theme_nightshade),
    TOKYO_NIGHT(KMR.strings.theme_tokyonight),
    EVERFOREST(KMR.strings.theme_everforest),

    // Eggiku themes, wave two
    ESPRESSO(KMR.strings.theme_espresso),
    SAKURA_DRIFT(KMR.strings.theme_sakuradrift),
    FROSTBITE(KMR.strings.theme_frostbite),
    THUNDERSTORM(KMR.strings.theme_thunderstorm),

    // Eggiku themes, wave three: darker and more refined
    OBSIDIAN_JADE(KMR.strings.theme_imperialjade),

    // Eggiku themes, wave four: each with its own little touches (Theme effects)
    OLD_ARCADE(KMR.strings.theme_oldarcade),
    RAINY_WINDOW(KMR.strings.theme_rainywindow),
    PARCHMENT_QUILL(KMR.strings.theme_parchmentquill),
    EGG_CARTON(KMR.strings.theme_eggcarton),
    CHERRY_COLA(KMR.strings.theme_cherrycola),

    // Eggiku themes, wave six
    MANGA_INK(KMR.strings.theme_mangaink),
    DEEP_SEA(KMR.strings.theme_deepsea),

    // Eggiku themes, wave seven
    GILDED_GLASS(KMR.strings.theme_gildedglass),

    // Eggiku matte themes: solid, flat surfaces with an optional texture, never glass
    MATTE_GRAPHITE(KMR.strings.theme_matte_graphite),
    MATTE_MOSS(KMR.strings.theme_matte_moss),
    MATTE_BLACK(KMR.strings.theme_matte_black),
    MATTE_RED(KMR.strings.theme_matte_red),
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

    // Eggiku manga and manhwa inspired themes
    ESTATE_MOGUL(KMR.strings.theme_estatemogul),
    OCCULT_OVERDRIVE(KMR.strings.theme_occultoverdrive),
    SECOND_BODY(KMR.strings.theme_secondbody),
    FORGE_GLOW(KMR.strings.theme_forgeglow),
    GO_VIRAL(KMR.strings.theme_goviral),
    SHADOW_MONARCH(KMR.strings.theme_shadowmonarch),

    // Eggiku style exclusives: only offered while their GUI is on, and outside the theme cap
    SYNTHWAVE(KMR.strings.theme_synthwave),
    NORTHERN_LIGHTS(KMR.strings.theme_northernlights),
    NEBULA(KMR.strings.theme_nebula),
    SKY_GARDEN(KMR.strings.theme_skygarden),
    DAYDREAM(KMR.strings.theme_daydream),
    CORAL_COVE(KMR.strings.theme_coralcove),

    /** Hidden until unlocked: type "wyatt" in the settings search and launch the rocket */
    GLIB_GLORB(KMR.strings.theme_glibglorb),

    /** Hidden until unlocked: tap the version in About 7 times */
    SUNNY_SIDE_UP(KMR.strings.theme_sunnysideup),

    /** Hidden until unlocked: search "insert coin" in settings */
    MIDNIGHT_ARCADE(KMR.strings.theme_midnightarcade),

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
    AppTheme.MATTE_MOSS,
    AppTheme.MATTE_BLACK,
    AppTheme.MATTE_RED,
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

/** Eggiku manga and manhwa inspired themes (no series names or logos) */
val MangaAppThemes = setOf(
    AppTheme.ESTATE_MOGUL,
    AppTheme.OCCULT_OVERDRIVE,
    AppTheme.SECOND_BODY,
    AppTheme.FORGE_GLOW,
    AppTheme.GO_VIRAL,
    AppTheme.SHADOW_MONARCH,
)

/**
 * Themes that belong to one GUI: they're offered only while that GUI is on, and they don't count
 * towards EGGIKU_THEME_CAP.
 */
val StyleAppThemes: Map<AppTheme, EggikuGui> = mapOf(
    AppTheme.SYNTHWAVE to EggikuGui.AURORA,
    AppTheme.NORTHERN_LIGHTS to EggikuGui.AURORA,
    AppTheme.NEBULA to EggikuGui.AURORA,
    AppTheme.SKY_GARDEN to EggikuGui.FLOATING_ISLANDS,
    AppTheme.DAYDREAM to EggikuGui.FLOATING_ISLANDS,
    AppTheme.CORAL_COVE to EggikuGui.FLOATING_ISLANDS,
)

/** The GUI this theme belongs to, or null for themes every GUI can use */
val AppTheme.exclusiveGui: EggikuGui? get() = StyleAppThemes[this]

/** Eggiku themes that stay out of the theme list until you find them */
val HiddenAppThemes = setOf(
    AppTheme.GLIB_GLORB,
    AppTheme.SUNNY_SIDE_UP,
    AppTheme.MIDNIGHT_ARCADE,
    AppTheme.GOLDEN_HOUR,
    AppTheme.DINO_EGG,
    AppTheme.EASTER_BASKET,
    // Earned by reading (see EarnedAppThemes)
    AppTheme.OLD_ARCADE,
)

/** The original secret themes, for the find-them-all achievement */
val SecretHuntThemes = setOf(
    AppTheme.GLIB_GLORB,
    AppTheme.SUNNY_SIDE_UP,
    AppTheme.MIDNIGHT_ARCADE,
    AppTheme.GOLDEN_HOUR,
    AppTheme.DINO_EGG,
    AppTheme.EASTER_BASKET,
)

/**
 * Hidden themes you earn by reading rather than find. "Show all themes" (Appearance) reveals these
 * without earning them; the secret ones still have to be found.
 */
val EarnedAppThemes = setOf(
    AppTheme.GOLDEN_HOUR,
    AppTheme.OLD_ARCADE,
)
// KMK <--

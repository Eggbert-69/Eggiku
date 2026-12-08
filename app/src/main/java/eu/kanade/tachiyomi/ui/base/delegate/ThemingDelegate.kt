package eu.kanade.tachiyomi.ui.base.delegate

import android.app.Activity
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.isNightMode
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

interface ThemingDelegate {
    fun applyAppTheme(activity: Activity)

    companion object {
        fun getThemeResIds(appTheme: AppTheme, isAmoled: Boolean): List<Int> {
            return buildList(2) {
                add(themeResources.getOrDefault(appTheme, R.style.Theme_Tachiyomi))
                // KMK -->
                if (isAmoled || appTheme == AppTheme.GLIB_GLORB) add(R.style.ThemeOverlay_Tachiyomi_Amoled)
                // KMK <--
            }
        }
    }
}

class ThemingDelegateImpl : ThemingDelegate {
    override fun applyAppTheme(activity: Activity) {
        val uiPreferences = Injekt.get<UiPreferences>()
        ThemingDelegate.getThemeResIds(
            // KMK -->
            uiPreferences.effectiveTheme(activity.isNightMode()),
            // KMK <--
            uiPreferences.themeDarkAmoled().get(),
        )
            .forEach(activity::setTheme)
    }
}

private val themeResources: Map<AppTheme, Int> = mapOf(
    AppTheme.MONET to R.style.Theme_Tachiyomi_Monet,
    AppTheme.CUSTOM to R.style.Theme_Tachiyomi_Custom,
    AppTheme.CATPPUCCIN to R.style.Theme_Tachiyomi_Catppuccin,
    AppTheme.GREEN_APPLE to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.LAVENDER to R.style.Theme_Tachiyomi_Lavender,
    AppTheme.MIDNIGHT_DUSK to R.style.Theme_Tachiyomi_MidnightDusk,
    AppTheme.MONOCHROME to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.NORD to R.style.Theme_Tachiyomi_Nord,
    AppTheme.STRAWBERRY_DAIQUIRI to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.TAKO to R.style.Theme_Tachiyomi_Tako,
    AppTheme.TEALTURQUOISE to R.style.Theme_Tachiyomi_TealTurquoise,
    AppTheme.YINYANG to R.style.Theme_Tachiyomi_YinYang,
    AppTheme.YOTSUBA to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.TIDAL_WAVE to R.style.Theme_Tachiyomi_TidalWave,
    AppTheme.COTTONCANDY to R.style.Theme_Tachiyomi_CottonCandy,
    AppTheme.MOCHA to R.style.Theme_Tachiyomi_Mocha,
    AppTheme.CLOUDFLARE to R.style.Theme_Tachiyomi_Cloudflare,
    AppTheme.SAPPHIRE to R.style.Theme_Tachiyomi_Sapphire,
    AppTheme.DOOM to R.style.Theme_Tachiyomi_Doom,
    AppTheme.MATRIX to R.style.Theme_Tachiyomi_Matrix,
    // KMK -->
    AppTheme.DRACULA to R.style.Theme_Tachiyomi_Dracula,
    AppTheme.GRUVBOX to R.style.Theme_Tachiyomi_Gruvbox,
    AppTheme.TOKYO_NIGHT to R.style.Theme_Tachiyomi_TokyoNight,
    AppTheme.ROSE_PINE to R.style.Theme_Tachiyomi_RosePine,
    AppTheme.EVERFOREST to R.style.Theme_Tachiyomi_Everforest,
    AppTheme.KANAGAWA to R.style.Theme_Tachiyomi_Kanagawa,
    AppTheme.ONE_DARK to R.style.Theme_Tachiyomi_OneDark,
    AppTheme.SOLARIZED to R.style.Theme_Tachiyomi_Solarized,
    AppTheme.GLIB_GLORB to R.style.Theme_Tachiyomi_Matrix,
    AppTheme.SUNNY_SIDE_UP to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.MIDNIGHT_ARCADE to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.HOT_SAUCE to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.GOLDEN_HOUR to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.DINO_EGG to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.EASTER_BASKET to R.style.Theme_Tachiyomi_CottonCandy,
    AppTheme.ESPRESSO to R.style.Theme_Tachiyomi_Mocha,
    AppTheme.INK_PAPER to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.MATCHA_LATTE to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.RAMEN_NIGHT to R.style.Theme_Tachiyomi_Mocha,
    AppTheme.SAKURA_DRIFT to R.style.Theme_Tachiyomi_CottonCandy,
    AppTheme.AURORA to R.style.Theme_Tachiyomi_TidalWave,
    AppTheme.CAMPFIRE to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.BUBBLE_TEA to R.style.Theme_Tachiyomi_Lavender,
    AppTheme.POCKET_PIXEL to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.FROSTBITE to R.style.Theme_Tachiyomi_Sapphire,
    AppTheme.THUNDERSTORM to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.OXBLOOD to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.MIDNIGHT_VELVET to R.style.Theme_Tachiyomi_MidnightDusk,
    AppTheme.OBSIDIAN_JADE to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.GRAPHITE to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.SMOKED_AMETHYST to R.style.Theme_Tachiyomi_Lavender,
    AppTheme.LIBRARY_AT_MIDNIGHT to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.KOI_POND to R.style.Theme_Tachiyomi_TealTurquoise,
    AppTheme.OLD_ARCADE to R.style.Theme_Tachiyomi_MidnightDusk,
    AppTheme.RAINY_WINDOW to R.style.Theme_Tachiyomi_TidalWave,
    AppTheme.PARCHMENT_QUILL to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.DEEP_SPACE_STATION to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.AUTUMN_ORCHARD to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.PORCELAIN to R.style.Theme_Tachiyomi_TidalWave,
    AppTheme.VOLCANIC to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.EGG_CARTON to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.DESERT_DUSK to R.style.Theme_Tachiyomi_Lavender,
    AppTheme.LIGHTHOUSE to R.style.Theme_Tachiyomi_TidalWave,
    AppTheme.CHERRY_COLA to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.SEA_GLASS to R.style.Theme_Tachiyomi_TealTurquoise,
    AppTheme.PAPER_LANTERN to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.MANGA_INK to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.DEEP_SEA to R.style.Theme_Tachiyomi_TidalWave,
    AppTheme.CLOUD_NINE to R.style.Theme_Tachiyomi_CottonCandy,
    AppTheme.KITSUNE to R.style.Theme_Tachiyomi_TokyoNight,
    AppTheme.GILDED_GLASS to R.style.Theme_Tachiyomi_TokyoNight,
    AppTheme.MATTE_GRAPHITE to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.MATTE_CHALKBOARD to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.MATTE_TERRACOTTA to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.MATTE_MOSS to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.MATTE_PAPER to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.MATTE_BLACK to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.MATTE_RED to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.MATTE_CRIMSON to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.MATTE_WHITE to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.MATTE_NAVY to R.style.Theme_Tachiyomi_Nord,
    AppTheme.MATTE_OLIVE to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.WEB_SLINGER to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.ARC_REACTOR to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.VIBRANIUM to R.style.Theme_Tachiyomi_Lavender,
    AppTheme.MYSTIC_SANCTUM to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.SYMBIOSIS to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.WEAPON_X to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.CHAOS_HEX to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.LUNAR_VENGEANCE to R.style.Theme_Tachiyomi_Monochrome,
    AppTheme.GOTHAM_PROTOCOL to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.SOLAR_SENTINEL to R.style.Theme_Tachiyomi_Sapphire,
    AppTheme.AMAZONIAN_LEGACY to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.SPEED_FORCE to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.EMERALD_OATH to R.style.Theme_Tachiyomi_GreenApple,
    AppTheme.LAST_LAUGH to R.style.Theme_Tachiyomi_Lavender,
    AppTheme.BEAUTIFUL_CHAOS to R.style.Theme_Tachiyomi_CottonCandy,
    AppTheme.AZARATH to R.style.Theme_Tachiyomi_Lavender,
    AppTheme.UNBREAKABLE to R.style.Theme_Tachiyomi_Yotsuba,
    AppTheme.VILTRUM_PRIME to R.style.Theme_Tachiyomi_StrawberryDaiquiri,
    AppTheme.ATOMIC_BLOOM to R.style.Theme_Tachiyomi_CottonCandy,
    AppTheme.COALITION_SCOUT to R.style.Theme_Tachiyomi_TealTurquoise,
    AppTheme.WARBORN to R.style.Theme_Tachiyomi_Mocha,
    AppTheme.IMPERIAL_RUIN to R.style.Theme_Tachiyomi_Monochrome,
    // KMK <--
)

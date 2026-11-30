package eu.kanade.presentation.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.materialkolor.DynamicMaterialExpressiveTheme
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.colorscheme.AuroraColorScheme
import eu.kanade.presentation.theme.colorscheme.AutumnOrchardColorScheme
import eu.kanade.presentation.theme.colorscheme.BaseColorScheme
import eu.kanade.presentation.theme.colorscheme.BubbleTeaColorScheme
import eu.kanade.presentation.theme.colorscheme.CampfireColorScheme
import eu.kanade.presentation.theme.colorscheme.CatppuccinColorScheme
import eu.kanade.presentation.theme.colorscheme.CherryColaColorScheme
import eu.kanade.presentation.theme.colorscheme.CloudflareColorScheme
import eu.kanade.presentation.theme.colorscheme.CottoncandyColorScheme
import eu.kanade.presentation.theme.colorscheme.CustomColorScheme
import eu.kanade.presentation.theme.colorscheme.DeepSpaceStationColorScheme
import eu.kanade.presentation.theme.colorscheme.DesertDuskColorScheme
import eu.kanade.presentation.theme.colorscheme.DinoEggColorScheme
import eu.kanade.presentation.theme.colorscheme.DoomColorScheme
import eu.kanade.presentation.theme.colorscheme.DraculaColorScheme
import eu.kanade.presentation.theme.colorscheme.EasterBasketColorScheme
import eu.kanade.presentation.theme.colorscheme.EggCartonColorScheme
import eu.kanade.presentation.theme.colorscheme.EspressoColorScheme
import eu.kanade.presentation.theme.colorscheme.EverforestColorScheme
import eu.kanade.presentation.theme.colorscheme.FrostbiteColorScheme
import eu.kanade.presentation.theme.colorscheme.GlibGlorbColorScheme
import eu.kanade.presentation.theme.colorscheme.GoldenHourColorScheme
import eu.kanade.presentation.theme.colorscheme.GraphiteColorScheme
import eu.kanade.presentation.theme.colorscheme.GreenAppleColorScheme
import eu.kanade.presentation.theme.colorscheme.GruvboxColorScheme
import eu.kanade.presentation.theme.colorscheme.HotSauceColorScheme
import eu.kanade.presentation.theme.colorscheme.InkPaperColorScheme
import eu.kanade.presentation.theme.colorscheme.KanagawaColorScheme
import eu.kanade.presentation.theme.colorscheme.KoiPondColorScheme
import eu.kanade.presentation.theme.colorscheme.LavenderColorScheme
import eu.kanade.presentation.theme.colorscheme.LibraryAtMidnightColorScheme
import eu.kanade.presentation.theme.colorscheme.LighthouseColorScheme
import eu.kanade.presentation.theme.colorscheme.MatchaLatteColorScheme
import eu.kanade.presentation.theme.colorscheme.MatrixColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightArcadeColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightDuskColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightVelvetColorScheme
import eu.kanade.presentation.theme.colorscheme.MochaColorScheme
import eu.kanade.presentation.theme.colorscheme.MonetColorScheme
import eu.kanade.presentation.theme.colorscheme.MonochromeColorScheme
import eu.kanade.presentation.theme.colorscheme.NordColorScheme
import eu.kanade.presentation.theme.colorscheme.ObsidianJadeColorScheme
import eu.kanade.presentation.theme.colorscheme.OldArcadeColorScheme
import eu.kanade.presentation.theme.colorscheme.OneDarkColorScheme
import eu.kanade.presentation.theme.colorscheme.OxbloodColorScheme
import eu.kanade.presentation.theme.colorscheme.PaperLanternColorScheme
import eu.kanade.presentation.theme.colorscheme.ParchmentQuillColorScheme
import eu.kanade.presentation.theme.colorscheme.PocketPixelColorScheme
import eu.kanade.presentation.theme.colorscheme.PorcelainColorScheme
import eu.kanade.presentation.theme.colorscheme.RainyWindowColorScheme
import eu.kanade.presentation.theme.colorscheme.RamenNightColorScheme
import eu.kanade.presentation.theme.colorscheme.RosePineColorScheme
import eu.kanade.presentation.theme.colorscheme.SakuraDriftColorScheme
import eu.kanade.presentation.theme.colorscheme.SapphireColorScheme
import eu.kanade.presentation.theme.colorscheme.SeaGlassColorScheme
import eu.kanade.presentation.theme.colorscheme.SmokedAmethystColorScheme
import eu.kanade.presentation.theme.colorscheme.SolarizedColorScheme
import eu.kanade.presentation.theme.colorscheme.StrawberryColorScheme
import eu.kanade.presentation.theme.colorscheme.SunnySideUpColorScheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.TakoColorScheme
import eu.kanade.presentation.theme.colorscheme.TealTurqoiseColorScheme
import eu.kanade.presentation.theme.colorscheme.ThunderstormColorScheme
import eu.kanade.presentation.theme.colorscheme.TidalWaveColorScheme
import eu.kanade.presentation.theme.colorscheme.TokyoNightColorScheme
import eu.kanade.presentation.theme.colorscheme.VolcanicColorScheme
import eu.kanade.presentation.theme.colorscheme.YinYangColorScheme
import eu.kanade.presentation.theme.colorscheme.YotsubaColorScheme
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.presentation.core.components.LocalLargeBadges
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.LocalGlibGlorb
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun TachiyomiTheme(
    appTheme: AppTheme? = null,
    amoled: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val uiPreferences = Injekt.get<UiPreferences>()
    BaseTachiyomiTheme(
        // KMK -->
        appTheme = appTheme ?: uiPreferences.effectiveTheme(isSystemInDarkTheme()),
        // KMK <--
        isAmoled = amoled ?: uiPreferences.themeDarkAmoled().get(),
        // KMK -->
        content = { GlassProvider(content) },
        // KMK <--
    )
}

// KMK -->
/** Theme based on Cover */
@Composable
fun TachiyomiTheme(
    seedColor: Color?,
    appTheme: AppTheme? = null,
    amoled: Boolean? = null,
    typography: Typography = MaterialTheme.typography,
    content: @Composable () -> Unit,
) {
    if (seedColor == null) {
        TachiyomiTheme(appTheme, amoled, content)
    } else {
        val uiPreferences = Injekt.get<UiPreferences>()
        val isAmoled = amoled ?: uiPreferences.themeDarkAmoled().get()
        DynamicMaterialExpressiveTheme(
            seedColor = seedColor,
            isAmoled = isAmoled,
            style = uiPreferences.themeCoverBasedStyle().get(),
            typography = typography,
            animate = true,
            content = { GlassProvider(content) },
        )
    }
}

/** Turns the Eggiku glass look on or off for everything inside the theme */
@Composable
private fun GlassProvider(content: @Composable () -> Unit) {
    val glassEnabled = remember { Injekt.get<UiPreferences>().glassEffect().get() }
    val largeBadges by remember { Injekt.get<LibraryPreferences>().largeBadges().changes() }
        .collectAsState(initial = Injekt.get<LibraryPreferences>().largeBadges().get())
    CompositionLocalProvider(
        LocalGlassEnabled provides glassEnabled,
        LocalLargeBadges provides largeBadges,
    ) {
        EggikuEffectsProvider { GlassContent(glassEnabled, content) }
    }
}

@Composable
private fun GlassContent(glassEnabled: Boolean, content: @Composable () -> Unit) {
    val font = remember { Injekt.get<UiPreferences>().eggikuFont().get() }
    if (glassEnabled || font != EggikuFont.SYSTEM) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            // Rounder, bubblier corners on cards, covers, menus, sheets and dialogs
            shapes = if (glassEnabled) BubblyShapes else MaterialTheme.shapes,
            typography = EggikuFonts.apply(MaterialTheme.typography, font),
            content = content,
        )
    } else {
        content()
    }
}

private val BubblyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)
// KMK <--

@Composable
fun TachiyomiPreviewTheme(
    appTheme: AppTheme = AppTheme.DEFAULT,
    isAmoled: Boolean = false,
    content: @Composable () -> Unit,
) = BaseTachiyomiTheme(appTheme, isAmoled, content)

@Composable
private fun BaseTachiyomiTheme(
    appTheme: AppTheme,
    isAmoled: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // KMK -->
    // Glib Glorb is always dark and always pure black
    val isGlibGlorb = appTheme == AppTheme.GLIB_GLORB
    val isDark = isSystemInDarkTheme() || isGlibGlorb || appTheme == AppTheme.MIDNIGHT_ARCADE
    // KMK <--
    MaterialExpressiveTheme(
        colorScheme = remember(appTheme, isDark, isAmoled) {
            getThemeColorScheme(
                context = context,
                appTheme = appTheme,
                isDark = isDark,
                isAmoled = isAmoled || isGlibGlorb,
            )
        },
        // KMK -->
        content = {
            CompositionLocalProvider(LocalGlibGlorb provides isGlibGlorb, content = content)
        },
        // KMK <--
    )
}

private fun getThemeColorScheme(
    context: Context,
    appTheme: AppTheme,
    isDark: Boolean,
    isAmoled: Boolean,
): ColorScheme {
    val colorScheme = when (appTheme) {
        AppTheme.MONET -> {
            MonetColorScheme(context)
        }
        // KMK -->
        AppTheme.CUSTOM -> {
            val uiPreferences = Injekt.get<UiPreferences>()
            CustomColorScheme(
                seed = Color(uiPreferences.colorTheme().get()),
                style = uiPreferences.customThemeStyle().get(),
            )
        }
        // KMK <--
        else -> {
            colorSchemes.getOrDefault(appTheme, TachiyomiColorScheme)
        }
    }
    // KMK -->
    val scheme = colorScheme.getColorScheme(
        isDark = isDark,
        isAmoled = isAmoled,
        overrideDarkSurfaceContainers = appTheme != AppTheme.MONET,
    )
    return if (appTheme == AppTheme.CUSTOM) scheme.withEggikuOverrides() else scheme
    // KMK <--
}

private val colorSchemes: Map<AppTheme, BaseColorScheme> = mapOf(
    AppTheme.DEFAULT to TachiyomiColorScheme,
    AppTheme.CATPPUCCIN to CatppuccinColorScheme,
    AppTheme.GREEN_APPLE to GreenAppleColorScheme,
    AppTheme.LAVENDER to LavenderColorScheme,
    AppTheme.MIDNIGHT_DUSK to MidnightDuskColorScheme,
    AppTheme.MONOCHROME to MonochromeColorScheme,
    AppTheme.NORD to NordColorScheme,
    AppTheme.STRAWBERRY_DAIQUIRI to StrawberryColorScheme,
    AppTheme.TAKO to TakoColorScheme,
    AppTheme.TEALTURQUOISE to TealTurqoiseColorScheme,
    AppTheme.TIDAL_WAVE to TidalWaveColorScheme,
    AppTheme.YINYANG to YinYangColorScheme,
    AppTheme.YOTSUBA to YotsubaColorScheme,
    AppTheme.CLOUDFLARE to CloudflareColorScheme,
    AppTheme.COTTONCANDY to CottoncandyColorScheme,
    AppTheme.DOOM to DoomColorScheme,
    AppTheme.MATRIX to MatrixColorScheme,
    AppTheme.MOCHA to MochaColorScheme,
    AppTheme.SAPPHIRE to SapphireColorScheme,
    // KMK -->
    AppTheme.DRACULA to DraculaColorScheme,
    AppTheme.GRUVBOX to GruvboxColorScheme,
    AppTheme.TOKYO_NIGHT to TokyoNightColorScheme,
    AppTheme.ROSE_PINE to RosePineColorScheme,
    AppTheme.EVERFOREST to EverforestColorScheme,
    AppTheme.KANAGAWA to KanagawaColorScheme,
    AppTheme.ONE_DARK to OneDarkColorScheme,
    AppTheme.SOLARIZED to SolarizedColorScheme,
    AppTheme.GLIB_GLORB to GlibGlorbColorScheme,
    AppTheme.SUNNY_SIDE_UP to SunnySideUpColorScheme,
    AppTheme.MIDNIGHT_ARCADE to MidnightArcadeColorScheme,
    AppTheme.HOT_SAUCE to HotSauceColorScheme,
    AppTheme.GOLDEN_HOUR to GoldenHourColorScheme,
    AppTheme.DINO_EGG to DinoEggColorScheme,
    AppTheme.EASTER_BASKET to EasterBasketColorScheme,
    AppTheme.ESPRESSO to EspressoColorScheme,
    AppTheme.INK_PAPER to InkPaperColorScheme,
    AppTheme.MATCHA_LATTE to MatchaLatteColorScheme,
    AppTheme.RAMEN_NIGHT to RamenNightColorScheme,
    AppTheme.SAKURA_DRIFT to SakuraDriftColorScheme,
    AppTheme.AURORA to AuroraColorScheme,
    AppTheme.CAMPFIRE to CampfireColorScheme,
    AppTheme.BUBBLE_TEA to BubbleTeaColorScheme,
    AppTheme.POCKET_PIXEL to PocketPixelColorScheme,
    AppTheme.FROSTBITE to FrostbiteColorScheme,
    AppTheme.THUNDERSTORM to ThunderstormColorScheme,
    AppTheme.OXBLOOD to OxbloodColorScheme,
    AppTheme.MIDNIGHT_VELVET to MidnightVelvetColorScheme,
    AppTheme.OBSIDIAN_JADE to ObsidianJadeColorScheme,
    AppTheme.GRAPHITE to GraphiteColorScheme,
    AppTheme.SMOKED_AMETHYST to SmokedAmethystColorScheme,
    AppTheme.LIBRARY_AT_MIDNIGHT to LibraryAtMidnightColorScheme,
    AppTheme.KOI_POND to KoiPondColorScheme,
    AppTheme.OLD_ARCADE to OldArcadeColorScheme,
    AppTheme.RAINY_WINDOW to RainyWindowColorScheme,
    AppTheme.PARCHMENT_QUILL to ParchmentQuillColorScheme,
    AppTheme.DEEP_SPACE_STATION to DeepSpaceStationColorScheme,
    AppTheme.AUTUMN_ORCHARD to AutumnOrchardColorScheme,
    AppTheme.PORCELAIN to PorcelainColorScheme,
    AppTheme.VOLCANIC to VolcanicColorScheme,
    AppTheme.EGG_CARTON to EggCartonColorScheme,
    AppTheme.DESERT_DUSK to DesertDuskColorScheme,
    AppTheme.LIGHTHOUSE to LighthouseColorScheme,
    AppTheme.CHERRY_COLA to CherryColaColorScheme,
    AppTheme.SEA_GLASS to SeaGlassColorScheme,
    AppTheme.PAPER_LANTERN to PaperLanternColorScheme,
    // KMK <--
)

// KMK -->
/** Eggiku: the current theme's background, for the reader's "Theme" background option */
fun eggikuThemeBackgroundArgb(context: Context, isDark: Boolean): Int {
    val prefs = Injekt.get<UiPreferences>()
    return getThemeColorScheme(
        context = context,
        appTheme = prefs.effectiveTheme(isDark),
        isDark = isDark,
        isAmoled = prefs.themeDarkAmoled().get(),
    ).background.toArgb()
}
// KMK <--

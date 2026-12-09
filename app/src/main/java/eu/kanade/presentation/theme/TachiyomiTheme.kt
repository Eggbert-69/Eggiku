package eu.kanade.presentation.theme

import android.content.Context
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.materialkolor.DynamicMaterialExpressiveTheme
import com.materialkolor.PaletteStyle
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.isMatte
import eu.kanade.presentation.manga.components.EggikuCoverLaunch
import eu.kanade.presentation.theme.colorscheme.AmazonianLegacyColorScheme
import eu.kanade.presentation.theme.colorscheme.ArcReactorColorScheme
import eu.kanade.presentation.theme.colorscheme.AtomicBloomColorScheme
import eu.kanade.presentation.theme.colorscheme.AuroraColorScheme
import eu.kanade.presentation.theme.colorscheme.AutumnOrchardColorScheme
import eu.kanade.presentation.theme.colorscheme.AzarathColorScheme
import eu.kanade.presentation.theme.colorscheme.BaseColorScheme
import eu.kanade.presentation.theme.colorscheme.BeautifulChaosColorScheme
import eu.kanade.presentation.theme.colorscheme.BubbleTeaColorScheme
import eu.kanade.presentation.theme.colorscheme.CampfireColorScheme
import eu.kanade.presentation.theme.colorscheme.CatppuccinColorScheme
import eu.kanade.presentation.theme.colorscheme.ChaosHexColorScheme
import eu.kanade.presentation.theme.colorscheme.CherryColaColorScheme
import eu.kanade.presentation.theme.colorscheme.CloudNineColorScheme
import eu.kanade.presentation.theme.colorscheme.CloudflareColorScheme
import eu.kanade.presentation.theme.colorscheme.CoalitionScoutColorScheme
import eu.kanade.presentation.theme.colorscheme.CottoncandyColorScheme
import eu.kanade.presentation.theme.colorscheme.CustomColorScheme
import eu.kanade.presentation.theme.colorscheme.DeepSeaColorScheme
import eu.kanade.presentation.theme.colorscheme.DeepSpaceStationColorScheme
import eu.kanade.presentation.theme.colorscheme.DesertDuskColorScheme
import eu.kanade.presentation.theme.colorscheme.DinoEggColorScheme
import eu.kanade.presentation.theme.colorscheme.DoomColorScheme
import eu.kanade.presentation.theme.colorscheme.DraculaColorScheme
import eu.kanade.presentation.theme.colorscheme.EasterBasketColorScheme
import eu.kanade.presentation.theme.colorscheme.EggCartonColorScheme
import eu.kanade.presentation.theme.colorscheme.EmeraldOathColorScheme
import eu.kanade.presentation.theme.colorscheme.EspressoColorScheme
import eu.kanade.presentation.theme.colorscheme.EverforestColorScheme
import eu.kanade.presentation.theme.colorscheme.FrostbiteColorScheme
import eu.kanade.presentation.theme.colorscheme.GildedGlassColorScheme
import eu.kanade.presentation.theme.colorscheme.GlibGlorbColorScheme
import eu.kanade.presentation.theme.colorscheme.GoldenHourColorScheme
import eu.kanade.presentation.theme.colorscheme.GothamProtocolColorScheme
import eu.kanade.presentation.theme.colorscheme.GraphiteColorScheme
import eu.kanade.presentation.theme.colorscheme.GreenAppleColorScheme
import eu.kanade.presentation.theme.colorscheme.GruvboxColorScheme
import eu.kanade.presentation.theme.colorscheme.HotSauceColorScheme
import eu.kanade.presentation.theme.colorscheme.ImperialRuinColorScheme
import eu.kanade.presentation.theme.colorscheme.InkPaperColorScheme
import eu.kanade.presentation.theme.colorscheme.KanagawaColorScheme
import eu.kanade.presentation.theme.colorscheme.KitsuneColorScheme
import eu.kanade.presentation.theme.colorscheme.KoiPondColorScheme
import eu.kanade.presentation.theme.colorscheme.LastLaughColorScheme
import eu.kanade.presentation.theme.colorscheme.LavenderColorScheme
import eu.kanade.presentation.theme.colorscheme.LibraryAtMidnightColorScheme
import eu.kanade.presentation.theme.colorscheme.LighthouseColorScheme
import eu.kanade.presentation.theme.colorscheme.LunarVengeanceColorScheme
import eu.kanade.presentation.theme.colorscheme.MangaInkColorScheme
import eu.kanade.presentation.theme.colorscheme.MatchaLatteColorScheme
import eu.kanade.presentation.theme.colorscheme.MatrixColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteBlackColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteChalkboardColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteCrimsonColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteGraphiteColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteMossColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteNavyColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteOliveColorScheme
import eu.kanade.presentation.theme.colorscheme.MattePaperColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteRedColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteTerracottaColorScheme
import eu.kanade.presentation.theme.colorscheme.MatteWhiteColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightArcadeColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightDuskColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightVelvetColorScheme
import eu.kanade.presentation.theme.colorscheme.MochaColorScheme
import eu.kanade.presentation.theme.colorscheme.MonetColorScheme
import eu.kanade.presentation.theme.colorscheme.MonochromeColorScheme
import eu.kanade.presentation.theme.colorscheme.MysticSanctumColorScheme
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
import eu.kanade.presentation.theme.colorscheme.SolarSentinelColorScheme
import eu.kanade.presentation.theme.colorscheme.SolarizedColorScheme
import eu.kanade.presentation.theme.colorscheme.SpeedForceColorScheme
import eu.kanade.presentation.theme.colorscheme.StrawberryColorScheme
import eu.kanade.presentation.theme.colorscheme.SunnySideUpColorScheme
import eu.kanade.presentation.theme.colorscheme.SymbiosisColorScheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.TakoColorScheme
import eu.kanade.presentation.theme.colorscheme.TealTurqoiseColorScheme
import eu.kanade.presentation.theme.colorscheme.ThunderstormColorScheme
import eu.kanade.presentation.theme.colorscheme.TidalWaveColorScheme
import eu.kanade.presentation.theme.colorscheme.TokyoNightColorScheme
import eu.kanade.presentation.theme.colorscheme.UnbreakableColorScheme
import eu.kanade.presentation.theme.colorscheme.VibraniumColorScheme
import eu.kanade.presentation.theme.colorscheme.ViltrumPrimeColorScheme
import eu.kanade.presentation.theme.colorscheme.VolcanicColorScheme
import eu.kanade.presentation.theme.colorscheme.WarbornColorScheme
import eu.kanade.presentation.theme.colorscheme.WeaponXColorScheme
import eu.kanade.presentation.theme.colorscheme.WebSlingerColorScheme
import eu.kanade.presentation.theme.colorscheme.YinYangColorScheme
import eu.kanade.presentation.theme.colorscheme.YotsubaColorScheme
import eu.kanade.tachiyomi.util.system.rememberSuperSaver
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.presentation.core.components.LocalLargeBadges
import tachiyomi.presentation.core.components.material.EggikuBackground
import tachiyomi.presentation.core.components.material.EggikuBackgroundStyle
import tachiyomi.presentation.core.components.material.EggikuComicWallpaper
import tachiyomi.presentation.core.components.material.EggikuCorners
import tachiyomi.presentation.core.components.material.EggikuGuiLook
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuMotionLevel
import tachiyomi.presentation.core.components.material.EggikuMotionSpeed
import tachiyomi.presentation.core.components.material.EggikuTexture
import tachiyomi.presentation.core.components.material.LocalEggikuBackground
import tachiyomi.presentation.core.components.material.LocalEggikuComicWallpaper
import tachiyomi.presentation.core.components.material.LocalEggikuCompactLists
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.LocalEggikuFlatTabBar
import tachiyomi.presentation.core.components.material.LocalEggikuGui
import tachiyomi.presentation.core.components.material.LocalEggikuMatte
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.LocalEggikuTexture
import tachiyomi.presentation.core.components.material.LocalEggikuTopBar
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.LocalGlassGrain
import tachiyomi.presentation.core.components.material.LocalGlassStrength
import tachiyomi.presentation.core.components.material.LocalGlassTint
import tachiyomi.presentation.core.components.material.LocalGlibGlorb
import tachiyomi.presentation.core.components.material.eggikuTapIndication
import tachiyomi.presentation.core.components.material.rememberReduceMotion
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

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
        // KMK -->
        // GUIs like Midnight Ink are true black on every theme
        isAmoled = amoled ?: uiPreferences.eggikuTrueBlack(),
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
    /** Overrides the cover-based palette style; the reader uses a calm one so its menus stay readable */
    style: PaletteStyle? = null,
    content: @Composable () -> Unit,
) {
    if (seedColor == null) {
        TachiyomiTheme(appTheme, amoled, content)
    } else {
        val uiPreferences = Injekt.get<UiPreferences>()
        val isAmoled = amoled ?: uiPreferences.eggikuTrueBlack()
        DynamicMaterialExpressiveTheme(
            seedColor = seedColor,
            isAmoled = isAmoled,
            style = style ?: uiPreferences.themeCoverBasedStyle().get(),
            typography = typography,
            animate = true,
            content = { GlassProvider(content) },
        )
    }
}

/** Turns the Eggiku glass look on or off for everything inside the theme */
@Composable
private fun GlassProvider(content: @Composable () -> Unit) {
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    // Matte themes are solid all the way: no glass, and a texture if you picked one
    val isDark = isSystemInDarkTheme()
    val matte = remember(isDark) { uiPreferences.effectiveTheme(isDark).isMatte }
    // The picked GUI (Settings > Appearance > GUI) sets the look; Custom uses the customizer's Style
    val gui = remember { uiPreferences.effectiveGui() }
    val guiLook = gui.look
    // Super battery saver swaps glass for solid panels and stops animations
    val superSaver = rememberSuperSaver()
    val glassEnabled = remember(matte, superSaver) { uiPreferences.glassEffect().get() && !matte && !superSaver }
    val texture = remember(matte) {
        if (matte) {
            EggikuTexture(uiPreferences.matteTexture().get(), uiPreferences.matteTextureStrength().get() / 100f)
        } else {
            null
        }
    }
    val largeBadges by remember { Injekt.get<LibraryPreferences>().largeBadges().changes() }
        .collectAsState(initial = Injekt.get<LibraryPreferences>().largeBadges().get())
    // Theme customizer > Style. Read once: the customizer previews changes itself and restarts the screen to
    // apply them, so nothing at the root of the app changes while you're using it
    val corners = remember { guiLook?.corners ?: uiPreferences.eggikuCorners().get() }
    val glassStrength = remember { guiLook?.glassStrength ?: uiPreferences.glassStrength().get() }
    val flatTabBar = remember { uiPreferences.flatTabBar().get() }
    val compactLists = remember { uiPreferences.compactLists().get() }
    val glassTint = remember { guiLook?.glassTint ?: uiPreferences.glassTint().get() }
    val glassGrain = remember { uiPreferences.glassGrain().get() }
    val topBar = remember { guiLook?.topBar ?: uiPreferences.topBarStyle().get() }
    val background = remember { uiPreferences.eggikuBackground().forGui(guiLook, uiPreferences) }
    // A comic theme's painted wallpaper, unless you've set your own background picture
    val comicWallpaper = remember(isDark) {
        val theme = uiPreferences.effectiveTheme(isDark).name
        EggikuComicWallpaper.forTheme(theme)?.takeIf {
            background?.style != EggikuBackgroundStyle.PICTURE && uiPreferences.comicWallpaper(theme).get()
        }
    }
    // Motion tab; the phone's "Remove animations" turns all of it off
    val systemStill = rememberReduceMotion()
    // Look screen > Motion; battery saver or a hot phone steps Full down to Calm, Super battery saver to Off
    val level by remember { uiPreferences.eggikuMotionLevel() }.collectAsState()
    val powerPaused = rememberPowerPaused()
    val motion = remember(systemStill, level, powerPaused, superSaver) {
        val effective = when {
            superSaver -> EggikuMotionLevel.OFF
            powerPaused && level == EggikuMotionLevel.FULL -> EggikuMotionLevel.CALM
            else -> level
        }
        EggikuMotion.decode(uiPreferences.eggikuMotion().get())
            .atLevel(effective)
            .let { if (systemStill) it.copy(speed = EggikuMotionSpeed.INSTANT) else it }
    }
    // The cover grows into the reader only when big movement is on
    SideEffect { EggikuCoverLaunch.allowed = !motion.still && !motion.reduceMotion }
    CompositionLocalProvider(
        LocalGlassEnabled provides glassEnabled,
        LocalLargeBadges provides largeBadges,
        LocalEggikuCorners provides corners,
        LocalGlassStrength provides glassStrength / 100f,
        LocalEggikuFlatTabBar provides flatTabBar,
        LocalEggikuCompactLists provides compactLists,
        LocalGlassTint provides glassTint / 100f,
        LocalGlassGrain provides glassGrain / 100f,
        LocalEggikuTopBar provides topBar,
        LocalEggikuBackground provides background,
        LocalEggikuComicWallpaper provides comicWallpaper,
        LocalEggikuMotion provides motion,
        LocalEggikuMatte provides matte,
        LocalEggikuTexture provides texture,
        LocalEggikuGui provides gui,
    ) {
        EggikuEffectsProvider { GlassContent(glassEnabled, corners, guiLook?.serif == true, content) }
    }
}

@Composable
private fun GlassContent(
    glassEnabled: Boolean,
    corners: EggikuCorners,
    serif: Boolean,
    content: @Composable () -> Unit,
) {
    val font = remember { Injekt.get<UiPreferences>().eggikuFont().get() }
    val textScale = remember { Injekt.get<UiPreferences>().textScale().get() / 100f }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        // Corners on cards, covers, menus, sheets and dialogs, as picked in the theme customizer
        shapes = eggikuShapes(corners, glassEnabled, MaterialTheme.shapes),
        typography = EggikuFonts.apply(MaterialTheme.typography, font)
            .let { if (serif) it.eggikuSerifHeadings() else it }
            .eggikuScaled(textScale),
        content = { EggikuTapProvider(content) },
    )
}

/** The tap look from Motion > Taps for anything that uses the default tap effect */
@Composable
fun EggikuTapProvider(content: @Composable () -> Unit) {
    val motion = LocalEggikuMotion.current
    val accent = MaterialTheme.colorScheme.primary
    val tap = remember(motion, accent) { eggikuTapIndication(motion, accent) }
    if (tap == null) {
        content()
    } else {
        CompositionLocalProvider(LocalIndication provides tap, content = content)
    }
}

/** The background picked in the theme customizer, or null for plain */
fun UiPreferences.eggikuBackground(): EggikuBackground? {
    val style = backgroundStyle().get()
    if (style == EggikuBackgroundStyle.PLAIN) return null
    return EggikuBackground(
        style = style,
        imagePath = backgroundImage().get().takeIf { it.isNotBlank() && File(it).exists() },
        blur = backgroundBlur().get(),
        dim = backgroundDim().get(),
    ).takeIf { it.visible }
}

/** The background a GUI wants: its color clouds, or plain. A picture of your own always stays */
private fun EggikuBackground?.forGui(look: EggikuGuiLook?, prefs: UiPreferences): EggikuBackground? {
    if (look == null || this?.style == EggikuBackgroundStyle.PICTURE) return this
    if (!look.mesh) return null
    return EggikuBackground(
        style = EggikuBackgroundStyle.MESH,
        imagePath = null,
        blur = prefs.backgroundBlur().get(),
        dim = prefs.backgroundDim().get(),
    )
}

/** Serif headings and titles, for GUIs like Midnight Ink; body text stays as it is */
fun Typography.eggikuSerifHeadings(): Typography {
    fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal)
    return copy(
        displayLarge = displayLarge.serif(),
        displayMedium = displayMedium.serif(),
        displaySmall = displaySmall.serif(),
        headlineLarge = headlineLarge.serif(),
        headlineMedium = headlineMedium.serif(),
        headlineSmall = headlineSmall.serif(),
        titleLarge = titleLarge.serif(),
    )
}

/** Every text style made [scale] times bigger (1 = as designed) */
fun Typography.eggikuScaled(scale: Float): Typography {
    if (scale == 1f) return this
    fun TextStyle.s() = copy(
        fontSize = if (fontSize.isSpecified) fontSize * scale else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight,
    )
    return copy(
        displayLarge = displayLarge.s(),
        displayMedium = displayMedium.s(),
        displaySmall = displaySmall.s(),
        headlineLarge = headlineLarge.s(),
        headlineMedium = headlineMedium.s(),
        headlineSmall = headlineSmall.s(),
        titleLarge = titleLarge.s(),
        titleMedium = titleMedium.s(),
        titleSmall = titleSmall.s(),
        bodyLarge = bodyLarge.s(),
        bodyMedium = bodyMedium.s(),
        bodySmall = bodySmall.s(),
        labelLarge = labelLarge.s(),
        labelMedium = labelMedium.s(),
        labelSmall = labelSmall.s(),
    )
}

/** Shapes for the chosen corners; Bubbly without the glass look keeps [fallback] */
fun eggikuShapes(corners: EggikuCorners, glassEnabled: Boolean, fallback: Shapes): Shapes = when (corners) {
    EggikuCorners.SHARP -> SharpShapes
    EggikuCorners.SOFT -> SoftShapes
    EggikuCorners.BUBBLY -> if (glassEnabled) BubblyShapes else fallback
}

private val SharpShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

private val SoftShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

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

// KMK -->
/** A theme's colors in light or dark, for previews that show a theme before it's picked (the Look screen) */
fun eggikuPreviewColorScheme(context: Context, appTheme: AppTheme, isDark: Boolean, isAmoled: Boolean) =
    getThemeColorScheme(
        context = context,
        appTheme = appTheme,
        isDark = isDark || appTheme == AppTheme.GLIB_GLORB || appTheme == AppTheme.MIDNIGHT_ARCADE,
        isAmoled = isAmoled || appTheme == AppTheme.GLIB_GLORB,
    )
// KMK <--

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
    return if (appTheme == AppTheme.CUSTOM) scheme.withEggikuOverrides(isDark) else scheme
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
    AppTheme.MANGA_INK to MangaInkColorScheme,
    AppTheme.DEEP_SEA to DeepSeaColorScheme,
    AppTheme.CLOUD_NINE to CloudNineColorScheme,
    AppTheme.KITSUNE to KitsuneColorScheme,
    AppTheme.GILDED_GLASS to GildedGlassColorScheme,
    AppTheme.MATTE_GRAPHITE to MatteGraphiteColorScheme,
    AppTheme.MATTE_CHALKBOARD to MatteChalkboardColorScheme,
    AppTheme.MATTE_TERRACOTTA to MatteTerracottaColorScheme,
    AppTheme.MATTE_MOSS to MatteMossColorScheme,
    AppTheme.MATTE_PAPER to MattePaperColorScheme,
    AppTheme.MATTE_BLACK to MatteBlackColorScheme,
    AppTheme.MATTE_RED to MatteRedColorScheme,
    AppTheme.MATTE_CRIMSON to MatteCrimsonColorScheme,
    AppTheme.MATTE_WHITE to MatteWhiteColorScheme,
    AppTheme.MATTE_NAVY to MatteNavyColorScheme,
    AppTheme.MATTE_OLIVE to MatteOliveColorScheme,
    AppTheme.WEB_SLINGER to WebSlingerColorScheme,
    AppTheme.ARC_REACTOR to ArcReactorColorScheme,
    AppTheme.VIBRANIUM to VibraniumColorScheme,
    AppTheme.MYSTIC_SANCTUM to MysticSanctumColorScheme,
    AppTheme.SYMBIOSIS to SymbiosisColorScheme,
    AppTheme.WEAPON_X to WeaponXColorScheme,
    AppTheme.CHAOS_HEX to ChaosHexColorScheme,
    AppTheme.LUNAR_VENGEANCE to LunarVengeanceColorScheme,
    AppTheme.GOTHAM_PROTOCOL to GothamProtocolColorScheme,
    AppTheme.SOLAR_SENTINEL to SolarSentinelColorScheme,
    AppTheme.AMAZONIAN_LEGACY to AmazonianLegacyColorScheme,
    AppTheme.SPEED_FORCE to SpeedForceColorScheme,
    AppTheme.EMERALD_OATH to EmeraldOathColorScheme,
    AppTheme.LAST_LAUGH to LastLaughColorScheme,
    AppTheme.BEAUTIFUL_CHAOS to BeautifulChaosColorScheme,
    AppTheme.AZARATH to AzarathColorScheme,
    AppTheme.UNBREAKABLE to UnbreakableColorScheme,
    AppTheme.VILTRUM_PRIME to ViltrumPrimeColorScheme,
    AppTheme.ATOMIC_BLOOM to AtomicBloomColorScheme,
    AppTheme.COALITION_SCOUT to CoalitionScoutColorScheme,
    AppTheme.WARBORN to WarbornColorScheme,
    AppTheme.IMPERIAL_RUIN to ImperialRuinColorScheme,
    // KMK <--
)

// KMK -->
/** Eggiku: a custom theme's full colors, for the theme customizer's live preview */
fun eggikuCustomScheme(theme: EggikuCustomTheme, isDark: Boolean): ColorScheme =
    CustomColorScheme(seed = Color(theme.seed), style = theme.paletteStyle)
        .getColorScheme(isDark = isDark, isAmoled = false, overrideDarkSurfaceContainers = true)
        .withEggikuRoles(theme.roles(isDark))

/** Eggiku: a built-in theme's colors, for "Start from" in the theme customizer */
fun eggikuThemeScheme(context: Context, appTheme: AppTheme, isDark: Boolean): ColorScheme =
    getThemeColorScheme(context = context, appTheme = appTheme, isDark = isDark, isAmoled = false)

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

package eu.kanade.presentation.more.settings.screen.appearance.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.EggikuTapProvider
import eu.kanade.presentation.theme.EggikuThemeColorRole
import eu.kanade.presentation.theme.EggikuThemeIcon
import eu.kanade.presentation.theme.eggikuScaled
import eu.kanade.presentation.theme.eggikuShapes
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuBackgroundLayer
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuEffectBackdrop
import tachiyomi.presentation.core.components.material.EggikuEffectStrength
import tachiyomi.presentation.core.components.material.EggikuMaterialKind
import tachiyomi.presentation.core.components.material.EggikuTexture
import tachiyomi.presentation.core.components.material.EggikuTopBarStyle
import tachiyomi.presentation.core.components.material.GlassDefaults
import tachiyomi.presentation.core.components.material.LocalEggikuBackground
import tachiyomi.presentation.core.components.material.LocalEggikuCompactLists
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.components.material.LocalEggikuEffectColors
import tachiyomi.presentation.core.components.material.LocalEggikuEffectMotion
import tachiyomi.presentation.core.components.material.LocalEggikuEffectStrength
import tachiyomi.presentation.core.components.material.LocalEggikuFlatTabBar
import tachiyomi.presentation.core.components.material.LocalEggikuMatte
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.LocalEggikuTexture
import tachiyomi.presentation.core.components.material.LocalEggikuTopBar
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.LocalGlassGrain
import tachiyomi.presentation.core.components.material.LocalGlassHazeState
import tachiyomi.presentation.core.components.material.LocalGlassStrength
import tachiyomi.presentation.core.components.material.LocalGlassTint
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.material
import tachiyomi.presentation.core.components.material.rememberReduceMotion
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// KMK -->

/** How easy one color is to read on another (WCAG contrast) */
object EggikuContrast {
    fun luminance(color: Color): Double = color.luminance().toDouble()

    fun ratio(a: Color, b: Color): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    /** The plain-words verdict for a contrast [ratio] */
    fun verdict(ratio: Double): StringResource = when {
        ratio >= 4.5 -> KMR.strings.theme_studio_contrast_easy
        ratio >= 3.0 -> KMR.strings.theme_studio_contrast_ok
        else -> KMR.strings.theme_studio_contrast_hard
    }

    fun tone(ratio: Double): Color = when {
        ratio >= 4.5 -> Color(0xFF4CAF7A)
        ratio >= 3.0 -> Color(0xFFE0A526)
        else -> Color(0xFFE5534B)
    }

    fun label(ratio: Double): String = "%.1f:1".format(ratio)

    /** Black or white, whichever reads better on [color] */
    fun onColor(color: Color): Color = if (ratio(Color(0xFF111111), color) > ratio(Color.White, color)) {
        Color(0xFF111111)
    } else {
        Color.White
    }

    /** Hue (0..360), saturation and value of [color] */
    fun hsv(color: Color): FloatArray {
        val out = FloatArray(3)
        android.graphics.Color.RGBToHSV(
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt(),
            out,
        )
        return out
    }

    fun fromHsv(hue: Float, saturation: Float, value: Float): Color =
        Color(android.graphics.Color.HSVToColor(floatArrayOf((hue % 360f + 360f) % 360f, saturation, value)))
}

internal fun EggikuThemeColorRole.title(): StringResource = when (this) {
    EggikuThemeColorRole.BACKGROUND -> KMR.strings.theme_studio_role_background
    EggikuThemeColorRole.CARDS -> KMR.strings.theme_studio_role_cards
    EggikuThemeColorRole.ACCENT -> KMR.strings.theme_studio_role_accent
    EggikuThemeColorRole.ACCENT2 -> KMR.strings.theme_studio_role_accent2
    EggikuThemeColorRole.TEXT -> KMR.strings.theme_studio_role_text
}

internal fun EggikuThemeColorRole.summary(): StringResource = when (this) {
    EggikuThemeColorRole.BACKGROUND -> KMR.strings.theme_studio_role_background_summary
    EggikuThemeColorRole.CARDS -> KMR.strings.theme_studio_role_cards_summary
    EggikuThemeColorRole.ACCENT -> KMR.strings.theme_studio_role_accent_summary
    EggikuThemeColorRole.ACCENT2 -> KMR.strings.theme_studio_role_accent2_summary
    EggikuThemeColorRole.TEXT -> KMR.strings.theme_studio_role_text_summary
}

/** The color [role] has in [scheme], automatic or not */
internal fun EggikuThemeColorRole.colorIn(scheme: ColorScheme): Color = when (this) {
    EggikuThemeColorRole.BACKGROUND -> scheme.background
    EggikuThemeColorRole.CARDS -> scheme.surfaceContainerLow
    EggikuThemeColorRole.ACCENT -> scheme.primary
    EggikuThemeColorRole.ACCENT2 -> scheme.tertiary
    EggikuThemeColorRole.TEXT -> scheme.onBackground
}

internal fun EggikuThemeIcon.vector(): ImageVector = when (this) {
    EggikuThemeIcon.FLAME -> Icons.Outlined.LocalFireDepartment
    EggikuThemeIcon.MOON -> Icons.Outlined.DarkMode
    EggikuThemeIcon.LEAF -> Icons.Outlined.Spa
    EggikuThemeIcon.STAR -> Icons.Outlined.Star
    EggikuThemeIcon.BOOK -> Icons.AutoMirrored.Outlined.MenuBook
    EggikuThemeIcon.WAVE -> Icons.Outlined.Waves
}

/** Name of the theme an effect comes from */
internal fun EggikuEffect.themeTitle(): StringResource? =
    AppTheme.entries.firstOrNull { it.name == name }?.titleRes

internal fun EggikuEffect.description(): StringResource = when (this) {
    EggikuEffect.LIBRARY_AT_MIDNIGHT -> KMR.strings.theme_studio_fx_library_at_midnight
    EggikuEffect.KOI_POND -> KMR.strings.theme_studio_fx_koi_pond
    EggikuEffect.OLD_ARCADE -> KMR.strings.theme_studio_fx_old_arcade
    EggikuEffect.RAINY_WINDOW -> KMR.strings.theme_studio_fx_rainy_window
    EggikuEffect.PARCHMENT_QUILL -> KMR.strings.theme_studio_fx_parchment_quill
    EggikuEffect.DEEP_SPACE_STATION -> KMR.strings.theme_studio_fx_deep_space_station
    EggikuEffect.AUTUMN_ORCHARD -> KMR.strings.theme_studio_fx_autumn_orchard
    EggikuEffect.PORCELAIN -> KMR.strings.theme_studio_fx_porcelain
    EggikuEffect.VOLCANIC -> KMR.strings.theme_studio_fx_volcanic
    EggikuEffect.EGG_CARTON -> KMR.strings.theme_studio_fx_egg_carton
    EggikuEffect.DESERT_DUSK -> KMR.strings.theme_studio_fx_desert_dusk
    EggikuEffect.LIGHTHOUSE -> KMR.strings.theme_studio_fx_lighthouse
    EggikuEffect.CHERRY_COLA -> KMR.strings.theme_studio_fx_cherry_cola
    EggikuEffect.SEA_GLASS -> KMR.strings.theme_studio_fx_sea_glass
    EggikuEffect.PAPER_LANTERN -> KMR.strings.theme_studio_fx_paper_lantern
    EggikuEffect.SAKURA_DRIFT -> KMR.strings.theme_studio_fx_sakura_drift
    EggikuEffect.FROSTBITE -> KMR.strings.theme_studio_fx_frostbite
    EggikuEffect.THUNDERSTORM -> KMR.strings.theme_studio_fx_thunderstorm
    EggikuEffect.CAMPFIRE -> KMR.strings.theme_studio_fx_campfire
    EggikuEffect.AURORA -> KMR.strings.theme_studio_fx_aurora
    EggikuEffect.BUBBLE_TEA -> KMR.strings.theme_studio_fx_bubble_tea
    EggikuEffect.RAMEN_NIGHT, EggikuEffect.ESPRESSO -> KMR.strings.theme_studio_fx_steam
    EggikuEffect.MATRIX -> KMR.strings.theme_studio_fx_matrix
    EggikuEffect.MIDNIGHT_ARCADE -> KMR.strings.theme_studio_fx_midnight_arcade
    EggikuEffect.GOLDEN_HOUR -> KMR.strings.theme_studio_fx_golden_hour
    EggikuEffect.EVERFOREST -> KMR.strings.theme_studio_fx_everforest
    EggikuEffect.TOKYO_NIGHT -> KMR.strings.theme_studio_fx_tokyo_night
    EggikuEffect.MANGA_INK -> KMR.strings.theme_studio_fx_manga_ink
    EggikuEffect.DEEP_SEA -> KMR.strings.theme_studio_fx_deep_sea
    EggikuEffect.CLOUD_NINE -> KMR.strings.theme_studio_fx_cloud_nine
    EggikuEffect.KITSUNE -> KMR.strings.theme_studio_fx_kitsune
    EggikuEffect.GILDED_GLASS -> KMR.strings.theme_studio_fx_gildedglass
    EggikuEffect.OBSIDIAN_JADE -> KMR.strings.theme_studio_fx_imperial_jade
    EggikuEffect.ESTATE_MOGUL -> KMR.strings.theme_studio_fx_estate_mogul
    EggikuEffect.OCCULT_OVERDRIVE -> KMR.strings.theme_studio_fx_occult_overdrive
    EggikuEffect.SECOND_BODY -> KMR.strings.theme_studio_fx_second_body
    EggikuEffect.FORGE_GLOW -> KMR.strings.theme_studio_fx_forge_glow
    EggikuEffect.GO_VIRAL -> KMR.strings.theme_studio_fx_go_viral
    EggikuEffect.SHADOW_MONARCH -> KMR.strings.theme_studio_fx_shadow_monarch
    // KMK -->
    else -> when (material()) {
        EggikuMaterialKind.ARCANE -> KMR.strings.theme_studio_fx_cu_arcane
        EggikuMaterialKind.SATIN -> KMR.strings.theme_studio_fx_cu_satin
        else -> KMR.strings.theme_studio_fx_cu_metal
    }
    // KMK <--
}

internal fun EggikuEffectStrength.label(): StringResource = when (this) {
    EggikuEffectStrength.SUBTLE -> KMR.strings.theme_studio_strength_subtle
    EggikuEffectStrength.NORMAL -> KMR.strings.theme_studio_strength_normal
    EggikuEffectStrength.BOLD -> KMR.strings.theme_studio_strength_bold
}

/** An effect as it looks behind a screen, for previews */
@Composable
internal fun EggikuEffectLayers(effect: EggikuEffect?, animate: Boolean, modifier: Modifier = Modifier) {
    if (effect == null) return
    CompositionLocalProvider(
        LocalEggikuEffect provides effect,
        LocalEggikuEffectMotion provides (animate && !rememberReduceMotion()),
    ) {
        EggikuEffectBackdrop(modifier)
    }
}

/**
 * Shows the Style choices you're trying (corners, glass, tab bar, font, spacing) inside the customizer
 * only. The rest of the app gets them when you apply or save
 */
@Composable
internal fun EggikuStylePreview(style: EggikuThemeStudioScreenModel.StyleDraft, content: @Composable () -> Unit) {
    val base = MaterialTheme.typography
    val family = style.font.family ?: FontFamily.Default
    // The app's text is already at its applied size, so scale from there to the size being tried
    val scale = style.textScale / Injekt.get<UiPreferences>().textScale().get().toFloat()
    val typography = remember(base, family, scale) { base.withFamily(family).eggikuScaled(scale) }
    // KMK -->
    val matte = LocalEggikuMatte.current
    // KMK <--
    CompositionLocalProvider(
        LocalEggikuCorners provides style.corners,
        LocalGlassStrength provides style.glassStrength / 100f,
        LocalEggikuFlatTabBar provides style.flatTabBar,
        LocalEggikuCompactLists provides style.compactLists,
        // Matte themes never use glass, and show the texture being tried
        LocalGlassEnabled provides (style.glass && !matte),
        LocalEggikuTexture provides EggikuTexture(style.texture, style.textureStrength / 100f).takeIf { matte },
        LocalEggikuEffectStrength provides style.effectStrength,
        LocalEggikuEffectColors provides style.effectColors,
        LocalGlassTint provides style.glassTint / 100f,
        LocalGlassGrain provides style.glassGrain / 100f,
        LocalEggikuTopBar provides style.topBar,
        LocalEggikuMotion provides style.motion,
        LocalEggikuBackground provides style.background,
    ) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            shapes = eggikuShapes(style.corners, style.glass, Shapes()),
            typography = typography,
            content = { EggikuTapProvider(content) },
        )
    }
}

private fun Typography.withFamily(family: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = family)
    return copy(
        displayLarge = displayLarge.f(),
        displayMedium = displayMedium.f(),
        displaySmall = displaySmall.f(),
        headlineLarge = headlineLarge.f(),
        headlineMedium = headlineMedium.f(),
        headlineSmall = headlineSmall.f(),
        titleLarge = titleLarge.f(),
        titleMedium = titleMedium.f(),
        titleSmall = titleSmall.f(),
        bodyLarge = bodyLarge.f(),
        bodyMedium = bodyMedium.f(),
        bodySmall = bodySmall.f(),
        labelLarge = labelLarge.f(),
        labelMedium = labelMedium.f(),
        labelSmall = labelSmall.f(),
    )
}

/**
 * A mini Library in the theme being made: your own covers, the category pills and the tab bar,
 * with the current corners, glass and effect.
 */
@Composable
internal fun EggikuThemePreviewCard(
    scheme: ColorScheme,
    effect: EggikuEffect?,
    covers: List<Manga>,
    modifier: Modifier = Modifier,
    /** Unfolded: fills the space it's given, with two rows of covers */
    tall: Boolean = false,
) {
    val corners = LocalEggikuCorners.current
    val outer = RoundedCornerShape(corners.card + 10.dp)
    val coverShape = RoundedCornerShape((corners.card - 6.dp).coerceAtLeast(4.dp))
    MaterialTheme(colorScheme = scheme, shapes = MaterialTheme.shapes, typography = MaterialTheme.typography) {
        // The preview's own glass is drawn without blur: it can't blur the screen it sits on
        CompositionLocalProvider(LocalGlassHazeState provides null) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .then(if (tall) Modifier.fillMaxHeight() else Modifier.height(176.dp))
                    .clip(outer)
                    .background(scheme.background)
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), outer),
            ) {
                LocalEggikuBackground.current?.let {
                    EggikuBackgroundLayer(it, Modifier.fillMaxWidth().fillMaxHeight())
                }
                EggikuEffectLayers(effect, animate = true, modifier = Modifier.fillMaxWidth().fillMaxHeight())
                Column {
                    PreviewTopBar(scheme)
                    Column(
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewPill(
                                stringResource(KMR.strings.theme_studio_preview_reading),
                                scheme.primary,
                                scheme.onPrimary,
                            )
                            PreviewPill(
                                stringResource(KMR.strings.theme_studio_preview_up_next),
                                scheme.surfaceContainerLow,
                                scheme.onSurface,
                            )
                            PreviewPill(
                                stringResource(KMR.strings.theme_studio_preview_done),
                                scheme.surfaceContainerLow,
                                scheme.onSurface,
                            )
                        }
                        repeat(if (tall) 2 else 1) { line ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0.7f, 0.4f, 0.9f, 0.2f).forEachIndexed { i, progress ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(if (tall) 150.dp else 84.dp)
                                            .clip(coverShape)
                                            .background(scheme.surfaceContainerLow),
                                    ) {
                                        covers.getOrNull(line * 4 + i)?.let { manga ->
                                            AsyncImage(
                                                model = manga,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(5.dp)
                                                .fillMaxWidth(progress)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(scheme.tertiary),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                PreviewTabBar(scheme, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun PreviewPill(text: String, background: Color, content: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = content,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun PreviewTabBar(scheme: ColorScheme, modifier: Modifier) {
    val flat = LocalEggikuFlatTabBar.current
    val barModifier = if (flat) {
        modifier
            .fillMaxWidth()
            .height(36.dp)
            .glass(shape = RectangleShape, outlined = false)
            .previewGrain()
    } else {
        modifier
            .padding(bottom = 8.dp)
            .width(200.dp)
            .height(36.dp)
            .glass(shape = GlassDefaults.BarShape)
            .previewGrain()
    }
    Row(
        modifier = barModifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(scheme.primary)
                .padding(horizontal = 12.dp, vertical = 3.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.MenuBook,
                null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
        listOf(Icons.Outlined.Notifications, Icons.Outlined.History, Icons.Outlined.Explore).forEach {
            Icon(it, null, tint = scheme.onSurface, modifier = Modifier.size(16.dp))
        }
    }
}

/** The preview's top bar, in the look picked under Style > Top bar */
@Composable
private fun PreviewTopBar(scheme: ColorScheme) {
    val style = LocalEggikuTopBar.current
    val frosted = style == EggikuTopBarStyle.FROSTED && LocalGlassEnabled.current
    val content = if (style == EggikuTopBarStyle.ACCENT) scheme.onPrimary else scheme.onBackground
    val bar = when (style) {
        EggikuTopBarStyle.ACCENT -> Modifier.background(scheme.primary)
        EggikuTopBarStyle.SOLID -> Modifier.background(scheme.surfaceContainer)
        EggikuTopBarStyle.FADE -> Modifier.background(
            Brush.verticalGradient(
                0f to scheme.background.copy(alpha = 0.94f),
                0.7f to scheme.background.copy(alpha = 0.7f),
                1f to Color.Transparent,
            ),
        )
        EggikuTopBarStyle.FROSTED -> if (frosted) {
            Modifier
                .glass(shape = RectangleShape, outlined = false)
                .previewGrain()
        } else {
            Modifier.background(scheme.surface)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(bar)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(MR.strings.label_library),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = content,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Outlined.Search, null, tint = content, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Icon(Icons.Outlined.FilterList, null, tint = content, modifier = Modifier.size(18.dp))
    }
}

/**
 * The preview's glass can't blur (it would blur the customizer itself), so it can't show the blur
 * library's grain either; this sprinkles the same amount of grain over it
 */
private fun Modifier.previewGrain(): Modifier = composed {
    val amount = LocalGlassGrain.current
    if (!LocalGlassEnabled.current || amount <= 0f) return@composed this
    drawWithCache {
        val random = Random(GRAIN_SEED)
        val count = (size.width * size.height / 12f).toInt().coerceAtMost(GRAIN_MAX_DOTS)
        val light = List(count) { Offset(random.nextFloat() * size.width, random.nextFloat() * size.height) }
        val dark = List(count) { Offset(random.nextFloat() * size.width, random.nextFloat() * size.height) }
        val alpha = (amount * 1.6f).coerceAtMost(0.6f)
        onDrawWithContent {
            drawContent()
            drawPoints(light, PointMode.Points, Color.White.copy(alpha = alpha), strokeWidth = 1.5f)
            drawPoints(dark, PointMode.Points, Color.Black.copy(alpha = alpha), strokeWidth = 1.5f)
        }
    }
}

private const val GRAIN_SEED = 7
private const val GRAIN_MAX_DOTS = 6000

/** Small grey heading above a group of controls */
@Composable
internal fun StudioLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Pill-shaped segmented choice, like Dark / Light */
@Composable
internal fun <T> StudioSegmented(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable RowScope.(T, Color) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(scheme.surfaceContainerLow)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            val fg = if (on) scheme.onPrimary else scheme.onSurfaceVariant
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (on) scheme.primary else Color.Transparent)
                    .clickable { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke(this, option, fg)
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A labelled switch on its own rounded row */
@Composable
internal fun StudioSwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalEggikuCorners.current.card))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
// KMK <--

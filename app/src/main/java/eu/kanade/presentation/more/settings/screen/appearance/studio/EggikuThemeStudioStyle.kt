package eu.kanade.presentation.more.settings.screen.appearance.studio

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.more.settings.screen.appearance.studio.EggikuThemeStudioScreenModel.StyleDraft
import eu.kanade.presentation.theme.EggikuFont
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuCorners
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuEffectColors
import tachiyomi.presentation.core.components.material.EggikuEffectStrength
import tachiyomi.presentation.core.components.material.EggikuTextureKind
import tachiyomi.presentation.core.components.material.EggikuTopBarStyle
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

// KMK -->

/**
 * Corners, glass, tab bar, font and spacing, for the whole app. Tried out here first; applied when
 * you tap Save in the bar at the bottom
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EggikuStyleSection(
    style: StyleDraft,
    covers: List<Manga>,
    onChange: ((StyleDraft) -> StyleDraft) -> Unit,
    onPicture: (Uri) -> Unit,
    onCover: (Manga) -> Unit,
) {
    // The slider moves smoothly; the choice is made when you let go
    var sliding by remember { mutableFloatStateOf(-1f) }
    val cardShape = RoundedCornerShape(LocalEggikuCorners.current.card)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_corners),
                trailing = stringResource(KMR.strings.theme_studio_corners_summary),
            )
            StudioSegmented(
                options = EggikuCorners.entries,
                selected = style.corners,
                label = {
                    stringResource(
                        when (it) {
                            EggikuCorners.SHARP -> KMR.strings.theme_studio_corners_sharp
                            EggikuCorners.SOFT -> KMR.strings.theme_studio_corners_soft
                            EggikuCorners.BUBBLY -> KMR.strings.theme_studio_corners_bubbly
                        },
                    )
                },
                onSelect = { corners -> onChange { it.copy(corners = corners) } },
                modifier = Modifier.fillMaxWidth(),
                leading = { option, tint ->
                    Box(
                        modifier = Modifier
                            .padding(end = 7.dp)
                            .size(14.dp)
                            .border(2.dp, tint, RoundedCornerShape(option.card / 3)),
                    )
                },
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioSwitchRow(
                title = stringResource(KMR.strings.theme_studio_glass_look),
                subtitle = stringResource(KMR.strings.theme_studio_glass_look_summary),
                checked = style.glass,
                onChange = { glass -> onChange { it.copy(glass = glass) } },
            )
            if (style.glass) {
                val shown = if (sliding >= 0f) sliding else style.glassStrength.toFloat()
                StudioLabel(
                    text = stringResource(KMR.strings.theme_studio_glass),
                    trailing = "${shown.roundToInt()}%",
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                )
                Slider(
                    value = shown,
                    onValueChange = { sliding = it },
                    onValueChangeFinished = {
                        if (sliding >= 0f) {
                            val strength = sliding.roundToInt()
                            onChange { it.copy(glassStrength = strength) }
                        }
                        sliding = -1f
                    },
                    valueRange = 0f..100f,
                    steps = 19,
                )
                Row(Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = stringResource(KMR.strings.theme_studio_glass_solid),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(KMR.strings.theme_studio_glass_clear),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StudioSlider(
                    title = stringResource(KMR.strings.theme_studio_glass_tint),
                    value = style.glassTint,
                    range = 0..100,
                    step = 5,
                    shown = { "$it%" },
                    onDone = { tint -> onChange { it.copy(glassTint = tint) } },
                    startLabel = stringResource(KMR.strings.theme_studio_glass_tint_neutral),
                    endLabel = stringResource(KMR.strings.theme_studio_glass_tint_accent),
                    modifier = Modifier.padding(top = 8.dp),
                )
                // The fine texture in frosted glass; 0 is perfectly smooth
                StudioSlider(
                    title = stringResource(KMR.strings.theme_studio_grain),
                    value = style.glassGrain,
                    range = 0..30,
                    step = 5,
                    shown = { "$it%" },
                    onDone = { grain -> onChange { it.copy(glassGrain = grain) } },
                    startLabel = stringResource(KMR.strings.theme_studio_grain_smooth),
                    endLabel = stringResource(KMR.strings.theme_studio_grain_grainy),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // KMK -->
        // Matte themes: a still texture behind everything
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(stringResource(KMR.strings.theme_studio_texture))
            Text(
                text = stringResource(KMR.strings.theme_studio_texture_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            StudioSegmented(
                options = EggikuTextureKind.entries,
                selected = style.texture,
                label = {
                    stringResource(
                        when (it) {
                            EggikuTextureKind.OFF -> KMR.strings.theme_studio_texture_off
                            EggikuTextureKind.FINE_GRAIN -> KMR.strings.theme_studio_texture_grain
                            EggikuTextureKind.BRUSHED -> KMR.strings.theme_studio_texture_brushed
                            EggikuTextureKind.FELT -> KMR.strings.theme_studio_texture_felt
                            EggikuTextureKind.STONE -> KMR.strings.theme_studio_texture_stone
                        },
                    )
                },
                onSelect = { texture -> onChange { it.copy(texture = texture) } },
                modifier = Modifier.fillMaxWidth(),
            )
            if (style.texture != EggikuTextureKind.OFF) {
                StudioSlider(
                    title = stringResource(KMR.strings.theme_studio_texture_strength),
                    value = style.textureStrength,
                    range = 10..100,
                    step = 10,
                    shown = { "$it%" },
                    onDone = { strength -> onChange { it.copy(textureStrength = strength) } },
                    startLabel = stringResource(KMR.strings.theme_studio_texture_faint),
                    endLabel = stringResource(KMR.strings.theme_studio_texture_strong),
                )
            }
        }
        // KMK <--

        StudioBackgroundPicker(
            style = style,
            covers = covers,
            onChange = onChange,
            onPicture = onPicture,
            onCover = onCover,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(stringResource(KMR.strings.theme_studio_top_bar))
            StudioSegmented(
                options = EggikuTopBarStyle.entries,
                selected = style.topBar,
                label = { stringResource(it.label()) },
                onSelect = { bar -> onChange { it.copy(topBar = bar) } },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(style.topBar.summary()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(stringResource(KMR.strings.theme_studio_tab_bar))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(false, true).forEach { option ->
                    TabBarOption(
                        flat = option,
                        selected = style.flatTabBar == option,
                        enabled = style.glass,
                        shape = cardShape,
                        onClick = { onChange { it.copy(flatTabBar = option) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(stringResource(KMR.strings.theme_studio_text))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EggikuFont.entries.forEach { option ->
                    val on = option == style.font
                    Text(
                        text = stringResource(option.title),
                        style = TextStyle(
                            fontFamily = option.family ?: FontFamily.Default,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(cardShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                width = 2.dp,
                                color = if (on) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = cardShape,
                            )
                            .clickable { onChange { it.copy(font = option) } }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
            StudioSlider(
                title = stringResource(KMR.strings.theme_studio_text_size),
                value = style.textScale,
                range = 85..130,
                step = 5,
                shown = { "$it%" },
                onDone = { scale -> onChange { it.copy(textScale = scale) } },
                startLabel = stringResource(KMR.strings.theme_studio_text_size_small),
                endLabel = stringResource(KMR.strings.theme_studio_text_size_big),
            )
            StudioSwitchRow(
                title = stringResource(KMR.strings.theme_studio_compact),
                subtitle = stringResource(KMR.strings.theme_studio_compact_summary),
                checked = style.compactLists,
                onChange = { compact -> onChange { it.copy(compactLists = compact) } },
            )
        }

        Text(
            text = stringResource(KMR.strings.theme_studio_style_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TabBarOption(
    flat: Boolean,
    selected: Boolean,
    enabled: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .height(76.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .border(2.dp, if (selected) scheme.primary else Color.Transparent, shape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Text(
            text = stringResource(
                if (flat) KMR.strings.theme_studio_tab_bar_flat else KMR.strings.theme_studio_tab_bar_floating,
            ),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(12.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (flat) {
                        Modifier.fillMaxWidth().height(16.dp)
                    } else {
                        Modifier.padding(bottom = 10.dp).fillMaxWidth(0.7f).height(16.dp).clip(CircleShape)
                    },
                )
                .background(scheme.surfaceContainerHighest),
        )
    }
}

/** Any theme's effect, on your own theme. Saved with the theme */
@Composable
internal fun EggikuEffectsSection(
    prefs: UiPreferences,
    scheme: ColorScheme,
    effectsOn: Boolean,
    onEffectsOn: (Boolean) -> Unit,
    strength: EggikuEffectStrength,
    onStrength: (EggikuEffectStrength) -> Unit,
    effectColors: EggikuEffectColors,
    onEffectColors: (EggikuEffectColors) -> Unit,
    selected: EggikuEffect?,
    onSelect: (EggikuEffect?) -> Unit,
) {
    val context = LocalContext.current
    val tileShape = RoundedCornerShape(LocalEggikuCorners.current.card)
    val options = remember { listOf<EggikuEffect?>(null) + EggikuEffect.entries }
    // Effects of themes you haven't found or earned yet stay locked
    val lockedEffects = remember {
        EggikuEffect.entries.filterTo(mutableSetOf()) { effect ->
            val theme = AppTheme.entries.firstOrNull { it.name == effect.name }
            theme != null && !prefs.isThemeAvailable(theme)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StudioSwitchRow(
            title = stringResource(KMR.strings.theme_studio_theme_effects),
            subtitle = stringResource(KMR.strings.theme_studio_theme_effects_summary),
            checked = effectsOn,
            onChange = onEffectsOn,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_strength),
                trailing = stringResource(KMR.strings.theme_studio_strength_summary),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            StudioSegmented(
                options = EggikuEffectStrength.entries,
                selected = strength,
                label = { stringResource(it.label()) },
                onSelect = onStrength,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        StudioEffectColors(selected = effectColors, onSelect = onEffectColors)
        val heading = selected?.themeTitle()?.let { stringResource(it) + ": " }.orEmpty()
        Text(
            text = selected?.let { heading + stringResource(it.description()) }
                ?: stringResource(KMR.strings.theme_studio_effect_none_summary),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        MaterialTheme(colorScheme = scheme) {
            Column(
                modifier = Modifier.alpha(if (effectsOn) 1f else 0.5f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { effect ->
                            val locked = effect != null && effect in lockedEffects
                            EffectTile(
                                effect = effect,
                                selected = effect == selected,
                                locked = locked,
                                shape = tileShape,
                                onClick = {
                                    if (locked) {
                                        context.toast(KMR.strings.theme_studio_effect_locked)
                                    } else {
                                        onSelect(effect)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Text(
            text = stringResource(KMR.strings.theme_studio_effects_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EffectTile(
    effect: EggikuEffect?,
    selected: Boolean,
    locked: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .height(88.dp)
            .clip(shape)
            .background(scheme.background)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f),
                shape = shape,
            )
            .clickable(onClick = onClick),
    ) {
        if (!locked) {
            EggikuEffectLayers(effect, animate = selected, modifier = Modifier.fillMaxWidth().fillMaxHeight())
        }
        if (effect == null || locked) {
            Icon(
                imageVector = if (locked) Icons.Outlined.Lock else Icons.Outlined.Block,
                contentDescription = null,
                tint = scheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 14.dp)
                    .size(22.dp),
            )
        }
        Text(
            text = effect?.themeTitle()?.let { stringResource(it) }
                ?: stringResource(KMR.strings.theme_studio_effect_none),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(scheme.background.copy(alpha = 0.7f))
                .padding(horizontal = 4.dp, vertical = 5.dp),
        )
    }
}
private fun EggikuTopBarStyle.label(): StringResource = when (this) {
    EggikuTopBarStyle.FROSTED -> KMR.strings.theme_studio_top_bar_frosted
    EggikuTopBarStyle.FADE -> KMR.strings.theme_studio_top_bar_fade
    EggikuTopBarStyle.SOLID -> KMR.strings.theme_studio_top_bar_solid
    EggikuTopBarStyle.ACCENT -> KMR.strings.theme_studio_top_bar_accent
}

private fun EggikuTopBarStyle.summary(): StringResource = when (this) {
    EggikuTopBarStyle.FROSTED -> KMR.strings.theme_studio_top_bar_frosted_summary
    EggikuTopBarStyle.FADE -> KMR.strings.theme_studio_top_bar_fade_summary
    EggikuTopBarStyle.SOLID -> KMR.strings.theme_studio_top_bar_solid_summary
    EggikuTopBarStyle.ACCENT -> KMR.strings.theme_studio_top_bar_accent_summary
}
// KMK <--

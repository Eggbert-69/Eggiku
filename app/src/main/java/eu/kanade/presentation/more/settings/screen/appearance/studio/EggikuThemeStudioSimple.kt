package eu.kanade.presentation.more.settings.screen.appearance.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuTextureKind
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Whether the customizer opens in its full editor rather than the simple page */
internal fun eggikuThemeStudioAdvanced() =
    Injekt.get<PreferenceStore>().getBoolean("eggiku_theme_studio_advanced", false)

private enum class SimpleLook { SOLID, GLASS, MATTE }

private val simpleSwatches = listOf(
    0xFFE8B04A, // yolk
    0xFF9A5A35, // espresso brown
    0xFFEE7B63, // coral
    0xFFE07AA6, // rose
    0xFF9B87F0, // grape
    0xFF5AA9EE, // sky
    0xFF3FC1B0, // teal
    0xFF8CC26A, // matcha
    0xFFE5484D, // red
    0xFFB9BEC7, // silver
    0xFF5CF08A, // alien green
).map { Color(it) }

/** The "Advanced" label and switch in the top bar */
@Composable
internal fun StudioAdvancedSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = { onChange(!checked) },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(40.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 14.dp, end = 6.dp),
        ) {
            Text(
                text = stringResource(KMR.strings.theme_studio_advanced),
                style = MaterialTheme.typography.labelLarge,
            )
            Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * The simple page: one color (everything else matches it), the look (Solid, Glass or Matte) and
 * the effect. The full editor is one switch away, with everything picked here carried over.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun EggikuSimpleSection(
    state: EggikuThemeStudioScreenModel.State,
    scheme: ColorScheme,
    screenModel: EggikuThemeStudioScreenModel,
    prefs: UiPreferences,
) {
    var showCovers by remember { mutableStateOf(false) }
    var showEffects by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(LocalEggikuCorners.current.card)
    val accentNow = state.roles.accent.takeIf { it != 0 } ?: scheme.primary.toArgb()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Your color
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_simple_color),
                trailing = stringResource(KMR.strings.theme_studio_simple_color_hint),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            FlowRow(
                maxItemsInEachRow = 6,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                simpleSwatches.forEach { color ->
                    val selected = color.toArgb() == accentNow
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .border(
                                BorderStroke(
                                    if (selected) 3.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                CircleShape,
                            )
                            .padding(if (selected) 5.dp else 0.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable(role = Role.RadioButton) { screenModel.setSimpleAccent(color.toArgb()) },
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = EggikuContrast.onColor(color),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                val coverLabel = stringResource(KMR.strings.theme_studio_from_cover)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable(role = Role.Button) { showCovers = true }
                        .semantics { contentDescription = coverLabel },
                ) {
                    if (state.loadingCover) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Look
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_simple_look),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            val look = when {
                state.style.texture != EggikuTextureKind.OFF -> SimpleLook.MATTE
                state.style.glass -> SimpleLook.GLASS
                else -> SimpleLook.SOLID
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SimpleLook.entries.forEach { option ->
                    val selected = option == look
                    Surface(
                        onClick = {
                            screenModel.changeStyle {
                                when (option) {
                                    SimpleLook.SOLID -> it.copy(glass = false, texture = EggikuTextureKind.OFF)
                                    SimpleLook.GLASS -> it.copy(glass = true, texture = EggikuTextureKind.OFF)
                                    SimpleLook.MATTE -> it.copy(
                                        glass = false,
                                        texture = it.texture.takeIf { t -> t != EggikuTextureKind.OFF }
                                            ?: EggikuTextureKind.FINE_GRAIN,
                                    )
                                }
                            }
                        },
                        shape = cardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            2.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(96.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(30.dp)
                                    .clip(
                                        RoundedCornerShape(
                                            when (option) {
                                                SimpleLook.SOLID -> 10.dp
                                                SimpleLook.GLASS -> 12.dp
                                                SimpleLook.MATTE -> 6.dp
                                            },
                                        ),
                                    )
                                    .background(
                                        when (option) {
                                            SimpleLook.SOLID -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            SimpleLook.GLASS -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                            SimpleLook.MATTE -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    )
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                            )
                            Text(
                                text = stringResource(
                                    when (option) {
                                        SimpleLook.SOLID -> KMR.strings.theme_studio_glass_solid
                                        SimpleLook.GLASS -> KMR.strings.theme_studio_glass
                                        SimpleLook.MATTE -> KMR.strings.theme_studio_simple_matte
                                    },
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // Effect
        val effect = state.draft.eggikuEffect.takeIf { state.style.effects }
        Surface(
            onClick = { showEffects = true },
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(KMR.strings.theme_studio_simple_effect),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = effect?.let { stringResource(it.description()) }
                            ?: stringResource(KMR.strings.theme_studio_effect_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
            }
        }

        Text(
            text = stringResource(KMR.strings.theme_studio_simple_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    if (showCovers) {
        EggikuCoverPickerDialog(
            covers = state.covers,
            onDismiss = { showCovers = false },
            onPick = {
                showCovers = false
                screenModel.startFromCover(it)
            },
        )
    }

    if (showEffects) {
        ModalBottomSheet(onDismissRequest = { showEffects = false }) {
            EggikuEffectsSection(
                prefs = prefs,
                scheme = scheme,
                effectsOn = state.style.effects,
                onEffectsOn = { on -> screenModel.changeStyle { it.copy(effects = on) } },
                strength = state.style.effectStrength,
                onStrength = { level -> screenModel.changeStyle { it.copy(effectStrength = level) } },
                effectColors = state.style.effectColors,
                onEffectColors = { mode -> screenModel.changeStyle { it.copy(effectColors = mode) } },
                selected = state.draft.eggikuEffect,
                onSelect = screenModel::setEffect,
            )
        }
    }
}
// KMK <--

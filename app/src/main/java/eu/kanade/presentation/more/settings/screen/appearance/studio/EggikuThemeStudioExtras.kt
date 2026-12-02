package eu.kanade.presentation.more.settings.screen.appearance.studio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.screen.appearance.studio.EggikuThemeStudioScreenModel.StyleDraft
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuBackgroundStyle
import tachiyomi.presentation.core.components.material.EggikuEffectColors
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

// KMK -->

/** A slider that moves smoothly and only makes its choice when you let go */
@Composable
internal fun StudioSlider(
    title: String,
    value: Int,
    range: IntRange,
    step: Int,
    shown: (Int) -> String,
    onDone: (Int) -> Unit,
    modifier: Modifier = Modifier,
    startLabel: String? = null,
    endLabel: String? = null,
) {
    var sliding by remember { mutableFloatStateOf(-1f) }
    val current = if (sliding >= 0f) sliding.roundToInt() else value
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        StudioLabel(text = title, trailing = shown(current), modifier = Modifier.padding(horizontal = 4.dp))
        Slider(
            value = if (sliding >= 0f) sliding else value.toFloat(),
            onValueChange = { sliding = it },
            onValueChangeFinished = {
                if (sliding >= 0f) onDone(sliding.roundToInt())
                sliding = -1f
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
        )
        if (startLabel != null && endLabel != null) {
            Row(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = startLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = endLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Plain, moving colors, or a picture (yours or one of your covers) behind every screen */
@Composable
internal fun StudioBackgroundPicker(
    style: StyleDraft,
    covers: List<Manga>,
    onChange: ((StyleDraft) -> StyleDraft) -> Unit,
    onPicture: (Uri) -> Unit,
    onCover: (Manga) -> Unit,
) {
    var showCovers by remember { mutableStateOf(false) }
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPicture)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StudioLabel(
            text = stringResource(KMR.strings.theme_studio_background),
            trailing = stringResource(KMR.strings.theme_studio_background_summary),
        )
        StudioSegmented(
            options = EggikuBackgroundStyle.entries,
            selected = style.backgroundStyle,
            label = {
                stringResource(
                    when (it) {
                        EggikuBackgroundStyle.PLAIN -> KMR.strings.theme_studio_background_plain
                        EggikuBackgroundStyle.MESH -> KMR.strings.theme_studio_background_mesh
                        EggikuBackgroundStyle.PICTURE -> KMR.strings.theme_studio_background_picture
                    },
                )
            },
            onSelect = { picked -> onChange { it.copy(backgroundStyle = picked) } },
            modifier = Modifier.fillMaxWidth(),
        )
        if (style.backgroundStyle == EggikuBackgroundStyle.PICTURE) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Image, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(KMR.strings.theme_studio_background_choose), maxLines = 1)
                }
                FilledTonalButton(onClick = { showCovers = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(KMR.strings.theme_studio_background_cover), maxLines = 1)
                }
            }
            if (style.backgroundImage.isBlank()) {
                Text(
                    text = stringResource(KMR.strings.theme_studio_background_none_yet),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StudioSlider(
                title = stringResource(KMR.strings.theme_studio_background_blur),
                value = style.backgroundBlur,
                range = 0..100,
                step = 5,
                shown = { "$it%" },
                onDone = { blur -> onChange { it.copy(backgroundBlur = blur) } },
            )
            StudioSlider(
                title = stringResource(KMR.strings.theme_studio_background_dim),
                value = style.backgroundDim,
                range = 0..90,
                step = 5,
                shown = { "$it%" },
                onDone = { dim -> onChange { it.copy(backgroundDim = dim) } },
            )
        }
    }
    if (showCovers) {
        EggikuCoverPickerDialog(
            covers = covers,
            onDismiss = { showCovers = false },
            onPick = {
                showCovers = false
                onCover(it)
            },
        )
    }
}

/** Theme colors, a slow rainbow, or plain white */
@Composable
internal fun StudioEffectColors(selected: EggikuEffectColors, onSelect: (EggikuEffectColors) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StudioLabel(
            text = stringResource(KMR.strings.theme_studio_effect_colors),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        StudioSegmented(
            options = EggikuEffectColors.entries,
            selected = selected,
            label = {
                stringResource(
                    when (it) {
                        EggikuEffectColors.THEME -> KMR.strings.theme_studio_effect_colors_theme
                        EggikuEffectColors.RAINBOW -> KMR.strings.theme_studio_effect_colors_rainbow
                        EggikuEffectColors.MONO -> KMR.strings.theme_studio_effect_colors_mono
                    },
                )
            },
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
// KMK <--

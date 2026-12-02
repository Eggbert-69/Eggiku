package eu.kanade.presentation.more.settings.screen.appearance.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.presentation.theme.EggikuThemeColorRole
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.EggikuBlurBehind
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/**
 * Eggiku color picker: a color square and hue slider, hex code, colors that go well with it,
 * colors from one of your covers, and a plain-words check that text stays readable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EggikuColorPickerSheet(
    role: EggikuThemeColorRole,
    initial: Int,
    autoColor: Color,
    scheme: ColorScheme,
    customText: Color?,
    recent: List<Int>,
    covers: List<Manga>,
    coverSwatches: List<Int>,
    loadingCover: Boolean,
    onPickCover: (Manga) -> Unit,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    val start = remember { EggikuContrast.hsv(if (initial != 0) Color(initial) else autoColor) }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    var auto by remember { mutableStateOf(initial == 0) }
    var showCovers by remember { mutableStateOf(false) }
    val color = EggikuContrast.fromHsv(hue, saturation, value)
    var hexText by remember { mutableStateOf(hexOf(color)) }

    fun set(newColor: Color) {
        val hsv = EggikuContrast.hsv(newColor)
        hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
        auto = false
        hexText = hexOf(newColor)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        EggikuBlurBehind()
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(role.title()),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(role.summary()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(KMR.strings.theme_studio_auto),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Switch(
                    checked = auto,
                    onCheckedChange = { on ->
                        if (on) set(autoColor)
                        auto = on
                    },
                )
            }

            SaturationValueSquare(
                hue = hue,
                saturation = saturation,
                value = value,
                onChange = { s, v ->
                    saturation = s
                    value = v
                    auto = false
                    hexText = hexOf(EggikuContrast.fromHsv(hue, s, v))
                },
            )
            HueBar(
                hue = hue,
                onChange = {
                    hue = it
                    auto = false
                    hexText = hexOf(EggikuContrast.fromHsv(it, saturation, value))
                },
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                )
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { text ->
                        val clean = text.uppercase().filter { it.isLetterOrDigit() || it == '#' }.take(7)
                        hexText = clean
                        parseHex(clean)?.let { set(it) }
                    },
                    label = { Text(stringResource(KMR.strings.theme_studio_hex)) },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = { showCovers = true }) {
                    Icon(Icons.Outlined.Colorize, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(KMR.strings.theme_studio_cover))
                }
            }

            if (loadingCover || coverSwatches.isNotEmpty()) {
                SwatchRow(
                    title = stringResource(KMR.strings.theme_studio_cover_colors),
                    colors = coverSwatches,
                    selected = color.toArgb(),
                    loading = loadingCover,
                    onPick = { set(Color(it)) },
                )
            }

            val harmonies = listOf(
                KMR.strings.theme_studio_harmony_opposite to EggikuContrast.fromHsv(hue + 180f, saturation, value),
                KMR.strings.theme_studio_harmony_neighbor to EggikuContrast.fromHsv(hue + 30f, saturation, value),
                KMR.strings.theme_studio_harmony_triad to EggikuContrast.fromHsv(hue + 120f, saturation, value),
                KMR.strings.theme_studio_harmony_softer to
                    EggikuContrast.fromHsv(hue, saturation * 0.55f, (value + 0.25f).coerceAtMost(1f)),
                KMR.strings.theme_studio_harmony_deeper to EggikuContrast.fromHsv(hue, saturation, value * 0.55f),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioLabel(stringResource(KMR.strings.theme_studio_goes_well))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    harmonies.forEach { (label, harmony) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { set(harmony) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(harmony)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            )
                            Text(
                                text = stringResource(label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (recent.isNotEmpty()) {
                SwatchRow(
                    title = stringResource(KMR.strings.theme_studio_recent),
                    colors = recent,
                    selected = color.toArgb(),
                    loading = false,
                    onPick = { set(Color(it)) },
                )
            }

            ContrastCard(role = role, color = if (auto) autoColor else color, scheme = scheme, customText = customText)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(MR.strings.action_cancel))
                }
                Button(
                    onClick = { onApply(if (auto) 0 else color.toArgb()) },
                    modifier = Modifier.weight(2f),
                ) {
                    Text(stringResource(KMR.strings.theme_studio_use_color))
                }
            }
        }
    }

    if (showCovers) {
        EggikuCoverPickerDialog(
            covers = covers,
            onDismiss = { showCovers = false },
            onPick = {
                showCovers = false
                onPickCover(it)
            },
        )
    }
}

@Composable
private fun SaturationValueSquare(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit,
) {
    val hueColor = EggikuContrast.fromHsv(hue, 1f, 1f)
    val currentOnChange by rememberUpdatedState(onChange)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                fun update(position: Offset) {
                    val s = (position.x / size.width).coerceIn(0f, 1f)
                    val v = 1f - (position.y / size.height).coerceIn(0f, 1f)
                    currentOnChange(s, v)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    update(down.position)
                    drag(down.id) { change ->
                        change.consume()
                        update(change.position)
                    }
                }
            },
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val center = Offset(saturation * size.width, (1f - value) * size.height)
        drawCircle(EggikuContrast.fromHsv(hue, saturation, value), 11.dp.toPx(), center)
        drawCircle(Color.White, 12.dp.toPx(), center, style = Stroke(3.dp.toPx()))
    }
}

@Composable
private fun HueBar(hue: Float, onChange: (Float) -> Unit) {
    val rainbow = remember { (0..6).map { EggikuContrast.fromHsv(it * 60f, 1f, 1f) } }
    val currentOnChange by rememberUpdatedState(onChange)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                fun update(position: Offset) = currentOnChange((position.x / size.width).coerceIn(0f, 1f) * 359.9f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    update(down.position)
                    drag(down.id) { change ->
                        change.consume()
                        update(change.position)
                    }
                }
            },
    ) {
        val barHeight = 16.dp.toPx()
        val top = (size.height - barHeight) / 2
        drawRoundRect(
            brush = Brush.horizontalGradient(rainbow),
            topLeft = Offset(0f, top),
            size = Size(size.width, barHeight),
            cornerRadius = CornerRadius(barHeight / 2),
        )
        val center = Offset(hue / 360f * size.width, size.height / 2)
        drawCircle(EggikuContrast.fromHsv(hue, 1f, 1f), 11.dp.toPx(), center)
        drawCircle(Color.White, 12.dp.toPx(), center, style = Stroke(3.dp.toPx()))
    }
}

@Composable
private fun SwatchRow(
    title: String,
    colors: List<Int>,
    selected: Int,
    loading: Boolean,
    onPick: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StudioLabel(title)
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp))
            return@Column
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(colors) { swatch ->
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(
                            width = if (swatch == selected) 3.dp else 1.dp,
                            color = if (swatch == selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        )
                        .clickable { onPick(swatch) },
                )
            }
        }
    }
}

/** "Text on this color: 7.2:1 · Easy to read", and the same against your background */
@Composable
private fun ContrastCard(role: EggikuThemeColorRole, color: Color, scheme: ColorScheme, customText: Color?) {
    val lines = buildList {
        when (role) {
            EggikuThemeColorRole.BACKGROUND, EggikuThemeColorRole.CARDS -> {
                val text = customText ?: EggikuContrast.onColor(color)
                add(KMR.strings.theme_studio_contrast_text_on_background to EggikuContrast.ratio(text, color))
            }
            EggikuThemeColorRole.ACCENT, EggikuThemeColorRole.ACCENT2 -> {
                val onAccent = EggikuContrast.onColor(color)
                add(KMR.strings.theme_studio_contrast_text_on to EggikuContrast.ratio(onAccent, color))
                add(KMR.strings.theme_studio_contrast_on_background to EggikuContrast.ratio(color, scheme.background))
            }
            EggikuThemeColorRole.TEXT -> {
                add(KMR.strings.theme_studio_contrast_on_background to EggikuContrast.ratio(color, scheme.background))
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        lines.forEach { (label, ratio) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EggikuContrast.tone(ratio)),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = EggikuContrast.label(ratio) + " · " + stringResource(EggikuContrast.verdict(ratio)),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Pick one of your library's covers */
@Composable
internal fun EggikuCoverPickerDialog(
    covers: List<Manga>,
    onDismiss: () -> Unit,
    onPick: (Manga) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(KMR.strings.theme_studio_pick_cover)) },
        text = {
            if (covers.isEmpty()) {
                Text(stringResource(KMR.strings.theme_studio_no_covers))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 420.dp),
                ) {
                    items(covers, key = { it.id }) { manga ->
                        AsyncImage(
                            model = manga,
                            contentDescription = manga.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onPick(manga) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}

private fun hexOf(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

private fun parseHex(text: String): Color? {
    val digits = text.removePrefix("#")
    if (digits.length != 6) return null
    val rgb = digits.toIntOrNull(16) ?: return null
    return Color(0xFF000000.toInt() or rgb)
}
// KMK <--

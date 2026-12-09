package eu.kanade.presentation.more.settings.screen.appearance

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.EggikuGuiApply
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** The name of a GUI, as shown in the picker */
@Composable
fun EggikuGui.title(): String = stringResource(
    when (this) {
        EggikuGui.FLOATING_ISLANDS -> KMR.strings.gui_floating_islands
        EggikuGui.MIDNIGHT_INK -> KMR.strings.gui_midnight_ink
        EggikuGui.AURORA -> KMR.strings.gui_aurora
        EggikuGui.CUSTOM -> KMR.strings.gui_classic
    },
)

/** A line on what a GUI looks like */
@Composable
fun EggikuGui.description(): String = stringResource(
    when (this) {
        EggikuGui.FLOATING_ISLANDS -> KMR.strings.gui_floating_islands_summary
        EggikuGui.MIDNIGHT_INK -> KMR.strings.gui_midnight_ink_summary
        EggikuGui.AURORA -> KMR.strings.gui_aurora_summary
        EggikuGui.CUSTOM -> KMR.strings.gui_classic_summary
    },
)

/** Picks [gui] and redraws the app with it */
fun applyEggikuGui(activity: Activity?, gui: EggikuGui) {
    EggikuGuiApply.pick(gui)
    EggikuGuiApply.restart(activity)
}

private val CoverColors = listOf(Color(0xFF2B4A6F), Color(0xFF5B3A29), Color(0xFF3F5B4A), Color(0xFF4A3F6B))

/**
 * A little phone showing a GUI's Library in the current theme's colors. [width] sets the size;
 * everything inside scales with it.
 */
@Composable
fun EggikuGuiPreview(gui: EggikuGui, selected: Boolean, width: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val k = width.value / 100f
    fun d(v: Float): Dp = (v * k).dp
    val ink = gui == EggikuGui.MIDNIGHT_INK
    val background = if (ink) Color.Black else scheme.background
    val text = if (ink) Color(0xFFEDE6D6) else scheme.onBackground
    val shape = RoundedCornerShape(d(16f))
    val ring by animateColorAsState(if (selected) accent else text.copy(alpha = 0.18f), label = "guiRing")
    val ringWidth by animateDpAsState(if (selected) 3.dp else 1.dp, label = "guiRingWidth")
    Box(
        modifier = modifier
            .size(width, width * 1.78f)
            .clip(shape)
            .background(background)
            .border(ringWidth, ring, shape),
    ) {
        when (gui) {
            EggikuGui.FLOATING_ISLANDS -> IslandsMini(accent, text, k)
            EggikuGui.MIDNIGHT_INK -> InkMini(text, k)
            EggikuGui.AURORA -> AuroraMini(accent, text, scheme.tertiary, k)
            EggikuGui.CUSTOM -> ClassicMini(accent, text, scheme.surfaceContainer, k)
        }
    }
}

@Composable
private fun MiniTitle(text: String, color: Color, k: Float, serif: Boolean = false, size: Float = 14f) {
    Text(
        text = text,
        color = color,
        fontSize = (size * k).sp,
        lineHeight = (size * 1.15f * k).sp,
        fontFamily = if (serif) FontFamily.Serif else null,
        fontWeight = if (serif) FontWeight.Normal else FontWeight.Bold,
        maxLines = 1,
    )
}

@Composable
private fun Block(width: Dp, height: Dp, color: Color, radius: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width, height)
            .clip(RoundedCornerShape(radius))
            .background(color),
    )
}

@Composable
private fun BoxScope.IslandsMini(accent: Color, text: Color, k: Float) {
    fun d(v: Float): Dp = (v * k).dp
    val glass = text.copy(alpha = 0.08f)
    Glow(accent, d(110f), Modifier.offset(x = d(35f), y = d(-35f)), 0.45f)
    Column(modifier = Modifier.padding(top = d(14f), start = d(9f), end = d(9f))) {
        MiniTitle(stringResource(MR.strings.label_library), text, k)
        Row(
            modifier = Modifier
                .padding(top = d(6f))
                .fillMaxWidth()
                .clip(RoundedCornerShape(d(10f)))
                .background(glass)
                .border(1.dp, text.copy(alpha = 0.14f), RoundedCornerShape(d(10f)))
                .padding(d(5f)),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(d(5f)),
        ) {
            Block(d(20f), d(29f), CoverColors[0], d(4f))
            Box(
                Modifier
                    .weight(1f)
                    .height(d(4f))
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        repeat(2) { row ->
            Row(modifier = Modifier.padding(top = d(6f)), horizontalArrangement = Arrangement.spacedBy(d(5f))) {
                repeat(3) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(d(30f))
                            .clip(RoundedCornerShape(d(6f)))
                            .background(CoverColors[(it + row + 1) % 4]),
                    )
                }
            }
        }
    }
    val pill = RoundedCornerShape(d(8f))
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(d(7f))
            .fillMaxWidth()
            .height(d(15f))
            .clip(pill)
            .background(text.copy(alpha = 0.1f))
            .border(1.dp, text.copy(alpha = 0.12f), pill),
    ) {
        Block(d(26f), d(9f), accent, d(5f), Modifier.padding(d(2f)))
    }
}

@Composable
private fun InkMini(text: Color, k: Float) {
    fun d(v: Float): Dp = (v * k).dp
    val copper = Color(0xFFD08A5E)
    Column(modifier = Modifier.padding(top = d(10f), start = d(8f), end = d(8f))) {
        Box(Modifier.align(Alignment.CenterHorizontally)) { MiniTitle("Eggiku", text, k, serif = true, size = 9f) }
        Box(
            Modifier
                .padding(top = d(4f))
                .fillMaxWidth()
                .height(1.dp)
                .background(text),
        )
        Row(modifier = Modifier.padding(top = d(3f)), horizontalArrangement = Arrangement.spacedBy(d(5f))) {
            repeat(5) {
                Block(d(11f), d(2f), if (it == 0) text else text.copy(alpha = 0.4f), 0.dp)
            }
        }
        Block(d(11f), d(1.5f), copper, 0.dp, Modifier.padding(top = d(2f)))
        Box(Modifier.padding(top = d(7f))) {
            MiniTitle(stringResource(MR.strings.label_library), text, k, serif = true, size = 19f)
        }
        repeat(5) { i ->
            Row(
                modifier = Modifier.padding(top = d(6f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(d(5f)),
            ) {
                Text(
                    text = "0${i + 1}",
                    color = text.copy(alpha = 0.5f),
                    fontSize = (6f * k).sp,
                    fontFamily = FontFamily.Serif,
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(d(3f))
                        .background(text.copy(alpha = 0.6f)),
                )
            }
            Box(
                Modifier
                    .padding(top = d(4f))
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(text.copy(alpha = 0.15f)),
            )
        }
    }
}

@Composable
private fun BoxScope.AuroraMini(accent: Color, text: Color, cloud: Color, k: Float) {
    fun d(v: Float): Dp = (v * k).dp
    Glow(Color(0xFFFF8A65), d(110f), Modifier.offset(x = d(-40f), y = d(90f)), 0.45f)
    Glow(cloud, d(110f), Modifier.offset(x = d(30f), y = d(120f)), 0.45f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(d(72f))
            .background(Brush.verticalGradient(listOf(CoverColors[0], CoverColors[0].copy(alpha = 0f)))),
    )
    Column(modifier = Modifier.padding(top = d(26f), start = d(8f), end = d(8f))) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(d(6f))) {
            Block(d(28f), d(40f), Color(0xFF3A5F8A), d(5f))
            Column(verticalArrangement = Arrangement.spacedBy(d(3f))) {
                Block(d(34f), d(4f), Color.White, d(2f))
                Block(d(24f), d(8f), text, d(4f))
            }
        }
        repeat(2) { shelf ->
            Block(d(30f), d(4f), text.copy(alpha = 0.8f), d(2f), Modifier.padding(top = d(9f)))
            Row(modifier = Modifier.padding(top = d(4f)), horizontalArrangement = Arrangement.spacedBy(d(4f))) {
                repeat(4) { Block(d(20f), d(29f), CoverColors[(it + shelf) % 4], d(4f)) }
            }
        }
    }
    Row(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(d(7f))
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(d(4f)),
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(d(15f))
                .clip(RoundedCornerShape(d(8f)))
                .background(text.copy(alpha = 0.12f)),
        ) {
            Block(d(18f), d(11f), text.copy(alpha = 0.25f), d(6f), Modifier.padding(d(2f)))
        }
        Block(d(15f), d(15f), accent, d(8f))
    }
}

@Composable
private fun BoxScope.ClassicMini(accent: Color, text: Color, bar: Color, k: Float) {
    fun d(v: Float): Dp = (v * k).dp
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .background(bar)
                .padding(start = d(8f), top = d(14f), bottom = d(5f)),
        ) {
            MiniTitle(stringResource(MR.strings.label_library), text, k, size = 11f)
        }
        Row(modifier = Modifier.padding(d(6f)), horizontalArrangement = Arrangement.spacedBy(d(4f))) {
            repeat(4) { Block(d(18f), d(5f), if (it == 0) accent else text.copy(alpha = 0.2f), d(3f)) }
        }
        repeat(3) { row ->
            Row(
                modifier = Modifier.padding(start = d(6f), end = d(6f), top = d(4f)),
                horizontalArrangement = Arrangement.spacedBy(d(4f)),
            ) {
                repeat(3) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(d(32f))
                            .clip(RoundedCornerShape(d(4f)))
                            .background(CoverColors[(it + row) % 4]),
                    )
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(bar)
            .padding(vertical = d(5f)),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        repeat(5) { Block(d(9f), d(7f), if (it == 0) accent else text.copy(alpha = 0.35f), d(4f)) }
    }
}

@Composable
private fun Glow(color: Color, size: Dp, modifier: Modifier, alpha: Float) {
    if (alpha <= 0f) return
    Box(
        modifier = modifier
            .size(size)
            .background(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent))),
    )
}

/** One GUI to tap: its preview with the name under it */
@Composable
private fun GuiChoice(gui: EggikuGui, selected: Boolean, width: Dp, onClick: () -> Unit) {
    val name = gui.title()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = name
            },
    ) {
        EggikuGuiPreview(gui = gui, selected = selected, width = width)
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        )
    }
}

/** A row of every GUI to swipe through; [selected] is highlighted */
@Composable
fun EggikuGuiRow(
    selected: EggikuGui,
    onPick: (EggikuGui) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 92.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    val state = rememberLazyListState(
        initialFirstVisibleItemIndex = (EggikuGui.styles.indexOf(selected) - 1).coerceAtLeast(0),
    )
    LazyRow(
        state = state,
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(EggikuGui.styles, key = { it.name }) { gui ->
            GuiChoice(gui = gui, selected = gui == selected, width = width) { onPick(gui) }
        }
    }
}

/** Settings > Appearance > GUI: the row of GUIs, with a line on the picked one */
@Composable
fun EggikuGuiSettingsPicker() {
    val context = LocalContext.current
    val prefs = remember { Injekt.get<UiPreferences>() }
    val picked by prefs.eggikuGui().collectAsState()
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = stringResource(KMR.strings.gui_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(12.dp))
        EggikuGuiRow(
            selected = picked,
            onPick = { gui -> if (gui != picked) applyEggikuGui(context as? Activity, gui) },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = picked.title() + " · " + picked.description(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

/**
 * After the update that brings GUIs: a sheet over the app asking you to pick one. Shown once; "Keep
 * my current look" leaves everything as it was (Custom).
 */
@Composable
fun EggikuGuiPrompt(themeName: String, onDone: () -> Unit) {
    val context = LocalContext.current
    var choice by rememberSaveable { mutableStateOf(EggikuGui.FLOATING_ISLANDS) }
    val keep = {
        Injekt.get<UiPreferences>().eggikuGuiAsked().set(true)
        onDone()
    }
    BackHandler(onBack = keep)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = keep),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val sheetShape: Shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                // Taps on the sheet stay on the sheet
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 12.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(40.dp, 5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)),
            )
            Column(modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 18.dp)) {
                Text(
                    text = stringResource(KMR.strings.gui_prompt_kicker),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(KMR.strings.gui_prompt_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    text = stringResource(KMR.strings.gui_prompt_text, themeName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            EggikuGuiRow(
                selected = choice,
                onPick = { choice = it },
                width = 104.dp,
                contentPadding = PaddingValues(horizontal = 22.dp),
                modifier = Modifier.padding(top = 18.dp),
            )
            Text(
                text = choice.title() + " · " + choice.description(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .heightIn(min = 40.dp),
            )
            Button(
                onClick = { applyEggikuGui(context as? Activity, choice) },
                modifier = Modifier
                    .padding(horizontal = 22.dp)
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(),
            ) {
                Text(stringResource(KMR.strings.gui_prompt_use, choice.title()), fontWeight = FontWeight.Bold)
            }
            TextButton(
                onClick = keep,
                modifier = Modifier
                    .padding(horizontal = 22.dp, vertical = 4.dp)
                    .fillMaxWidth(),
            ) {
                Text(stringResource(KMR.strings.gui_prompt_keep))
            }
            Text(
                text = stringResource(KMR.strings.gui_prompt_footer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Onboarding's "Pick your style": one big preview with arrows. The pick is saved right away and
 * shows when onboarding finishes.
 */
@Composable
fun EggikuGuiOnboardingPicker() {
    val prefs = remember { Injekt.get<UiPreferences>() }
    val styles = EggikuGui.styles
    var index by rememberSaveable {
        mutableStateOf(styles.indexOf(prefs.eggikuGui().get()).coerceAtLeast(0))
    }
    val gui = styles[index]
    LaunchedEffect(gui) {
        // New users never need the update prompt
        EggikuGuiApply.pick(gui)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = stringResource(KMR.strings.gui_step_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(KMR.strings.gui_step_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(top = 20.dp),
        ) {
            FilledTonalIconButton(onClick = { index = (index + styles.size - 1) % styles.size }) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = stringResource(KMR.strings.gui_previous),
                )
            }
            EggikuGuiPreview(gui = gui, selected = true, width = 160.dp)
            FilledTonalIconButton(onClick = { index = (index + 1) % styles.size }) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = stringResource(KMR.strings.gui_next),
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 14.dp),
        ) {
            styles.forEachIndexed { i, _ ->
                val dotWidth by animateDpAsState(if (i == index) 18.dp else 6.dp, label = "guiDot")
                Box(
                    Modifier
                        .size(dotWidth, 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (i == index) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                            },
                        ),
                )
            }
        }
        Text(
            text = gui.title(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = gui.description(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
        )
    }
}
// KMK <--

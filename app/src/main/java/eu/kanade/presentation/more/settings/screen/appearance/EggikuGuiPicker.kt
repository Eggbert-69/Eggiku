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
import tachiyomi.presentation.core.components.material.EggikuCorners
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
        EggikuGui.AURORA_GLASS -> KMR.strings.gui_aurora_glass
        EggikuGui.INK_GLASS -> KMR.strings.gui_ink_glass
        EggikuGui.NIGHT_AURORA -> KMR.strings.gui_night_aurora
        EggikuGui.PEARL_ISLANDS -> KMR.strings.gui_pearl_islands
        EggikuGui.GALLERY -> KMR.strings.gui_gallery
        EggikuGui.CUSTOM -> KMR.strings.gui_custom
    },
)

/** A line on what a GUI looks like */
@Composable
fun EggikuGui.description(): String = stringResource(
    when (this) {
        EggikuGui.FLOATING_ISLANDS -> KMR.strings.gui_floating_islands_summary
        EggikuGui.MIDNIGHT_INK -> KMR.strings.gui_midnight_ink_summary
        EggikuGui.AURORA_GLASS -> KMR.strings.gui_aurora_glass_summary
        EggikuGui.INK_GLASS -> KMR.strings.gui_ink_glass_summary
        EggikuGui.NIGHT_AURORA -> KMR.strings.gui_night_aurora_summary
        EggikuGui.PEARL_ISLANDS -> KMR.strings.gui_pearl_islands_summary
        EggikuGui.GALLERY -> KMR.strings.gui_gallery_summary
        EggikuGui.CUSTOM -> KMR.strings.gui_custom_summary
    },
)

/** Picks [gui] and redraws the app with it */
fun applyEggikuGui(activity: Activity?, gui: EggikuGui) {
    EggikuGuiApply.pick(gui)
    EggikuGuiApply.restart(activity)
}

private val CoverColors = listOf(Color(0xFF2B4A6F), Color(0xFF5B3A29), Color(0xFF3F5B4A), Color(0xFF4A3F6B))

/**
 * A little phone showing a GUI's Library, painted in the current theme's accent. [width] sets the
 * size; everything inside scales with it.
 */
@Composable
fun EggikuGuiPreview(gui: EggikuGui, selected: Boolean, width: Dp, modifier: Modifier = Modifier) {
    val look = gui.look ?: return
    val accent = MaterialTheme.colorScheme.primary
    val k = width.value / 100f
    fun d(v: Float): Dp = (v * k).dp
    val background = when (gui) {
        EggikuGui.PEARL_ISLANDS -> Color(0xFFF6F1E8)
        EggikuGui.AURORA_GLASS -> Color(0xFFEDE7F6)
        EggikuGui.FLOATING_ISLANDS -> Color(0xFF08080A)
        else -> Color.Black
    }
    val ink = if (look.dark) Color(0xFFF2EEE6) else Color(0xFF1C1917)
    val glass = if (look.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.6f)
    val edge = if (look.dark) Color.White.copy(alpha = 0.16f) else Color.White
    val cardRadius = when (look.corners) {
        EggikuCorners.SHARP -> d(3f)
        EggikuCorners.SOFT -> d(8f)
        EggikuCorners.BUBBLY -> d(11f)
    }
    val shape = RoundedCornerShape(d(16f))
    val ring by animateColorAsState(if (selected) accent else ink.copy(alpha = 0.18f), label = "guiRing")
    val ringWidth by animateDpAsState(if (selected) 3.dp else 1.dp, label = "guiRingWidth")
    Box(
        modifier = modifier
            .size(width, width * 1.78f)
            .clip(shape)
            .background(background)
            .border(ringWidth, ring, shape),
    ) {
        // Glows behind the glass: the accent, plus color clouds for the aurora GUIs
        Glow(accent, d(110f), Modifier.offset(x = d(35f), y = d(-35f)), if (gui == EggikuGui.MIDNIGHT_INK) 0f else 0.5f)
        if (look.mesh) {
            Glow(Color(0xFFFF8A65), d(100f), Modifier.offset(x = d(-40f), y = d(70f)), 0.55f)
            Glow(MaterialTheme.colorScheme.tertiary, d(100f), Modifier.offset(x = d(30f), y = d(110f)), 0.5f)
        }
        Column(modifier = Modifier.padding(top = d(16f), start = d(9f), end = d(9f))) {
            Text(
                text = stringResource(MR.strings.label_library),
                color = ink,
                fontSize = (if (look.serif) 17f * k else 14f * k).sp,
                lineHeight = (18f * k).sp,
                fontFamily = if (look.serif) FontFamily.Serif else null,
                fontWeight = if (look.serif) FontWeight.Normal else FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.height(d(7f)))
            when (gui) {
                EggikuGui.GALLERY -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = d(6f))
                            .size(d(54f), d(78f))
                            .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.6f), Color.Transparent)))
                            .padding(d(4f))
                            .clip(RoundedCornerShape(d(5f)))
                            .background(CoverColors[0]),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = d(8f))
                            .size(d(40f), d(4f))
                            .clip(CircleShape)
                            .background(ink.copy(alpha = 0.7f)),
                    )
                }
                EggikuGui.MIDNIGHT_INK -> repeat(3) { ListLine(ink, CoverColors[it + 1], ink.copy(alpha = 0.2f), k) }
                else -> {
                    val cardShape = RoundedCornerShape(cardRadius)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(glass)
                            .border(1.dp, edge, cardShape)
                            .padding(d(5f)),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(d(5f)),
                    ) {
                        Box(
                            Modifier
                                .size(d(20f), d(29f))
                                .clip(RoundedCornerShape(d(3f)))
                                .background(CoverColors[0]),
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .height(d(4f))
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                    if (gui == EggikuGui.FLOATING_ISLANDS || gui == EggikuGui.PEARL_ISLANDS) {
                        Row(
                            modifier = Modifier.padding(top = d(6f)),
                            horizontalArrangement = Arrangement.spacedBy(d(5f)),
                        ) {
                            repeat(3) {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(d(34f))
                                        .clip(RoundedCornerShape(cardRadius / 2))
                                        .background(CoverColors[it + 1]),
                                )
                            }
                        }
                    } else {
                        repeat(3) { ListLine(ink, CoverColors[it + 1], ink.copy(alpha = 0.1f), k) }
                    }
                }
            }
        }
        TabBar(look.flatTabBar, look.dark, accent, ink, k)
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

@Composable
private fun ListLine(ink: Color, cover: Color, rule: Color, k: Float) {
    fun d(v: Float): Dp = (v * k).dp
    Column(modifier = Modifier.padding(top = d(5f))) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(5f))) {
            Box(
                Modifier
                    .size(d(10f), d(14f))
                    .clip(RoundedCornerShape(d(2f)))
                    .background(cover),
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(d(3f))
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.55f)),
            )
        }
        Box(
            Modifier
                .padding(top = d(5f))
                .fillMaxWidth()
                .height(1.dp)
                .background(rule),
        )
    }
}

@Composable
private fun BoxScope.TabBar(flat: Boolean, dark: Boolean, accent: Color, ink: Color, k: Float) {
    fun d(v: Float): Dp = (v * k).dp
    if (flat) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(d(16f))
                .background(ink.copy(alpha = 0.04f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ink.copy(alpha = 0.2f)),
            )
            Box(
                Modifier
                    .padding(start = d(9f), top = d(6f))
                    .size(d(14f), d(2f))
                    .background(accent),
            )
        }
    } else {
        val pill = RoundedCornerShape(d(8f))
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(d(7f))
                .fillMaxWidth()
                .height(d(15f))
                .clip(pill)
                .background(if (dark) Color(0xD9222020) else Color.White.copy(alpha = 0.85f))
                .border(1.dp, ink.copy(alpha = 0.12f), pill),
        ) {
            Box(
                Modifier
                    .padding(d(2f))
                    .size(d(24f), d(9f))
                    .clip(RoundedCornerShape(d(5f)))
                    .background(accent),
            )
        }
    }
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
            text = if (picked == EggikuGui.CUSTOM) {
                stringResource(KMR.strings.gui_custom_summary)
            } else {
                picked.title() + " · " + picked.description()
            },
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

package eu.kanade.presentation.more.settings.screen.appearance.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.EggikuCelebration
import eu.kanade.presentation.components.EggikuCelebrations
import eu.kanade.presentation.more.settings.screen.appearance.studio.EggikuThemeStudioScreenModel.StyleDraft
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.EggikuBadgeMotion
import tachiyomi.presentation.core.components.material.EggikuListMotion
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuMotionLook
import tachiyomi.presentation.core.components.material.EggikuPageTurn
import tachiyomi.presentation.core.components.material.EggikuRankMotion
import tachiyomi.presentation.core.components.material.EggikuReaderMenuMotion
import tachiyomi.presentation.core.components.material.EggikuScreenMotion
import tachiyomi.presentation.core.components.material.EggikuSheetMotion
import tachiyomi.presentation.core.components.material.EggikuTabMotion
import tachiyomi.presentation.core.components.material.EggikuTapMotion
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// KMK -->

/**
 * Motion tab of the theme customizer: pick one of four looks (each card plays a little preview),
 * flip a few extras, and fine-tune each part if you want to, with a moving preview on every choice
 */
@Composable
internal fun EggikuMotionSection(
    style: StyleDraft,
    onChange: ((StyleDraft) -> StyleDraft) -> Unit,
) {
    val motion = style.motion
    fun set(change: (EggikuMotion) -> EggikuMotion) = onChange { it.copy(motion = change(it.motion)) }
    var fineTune by rememberSaveable { mutableStateOf(false) }
    val changes = motion.changesFromLook()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = stringResource(KMR.strings.motion_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(KMR.strings.motion_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        EggikuMotionLook.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { look ->
                    LookCard(
                        look = look,
                        selected = motion.look == look,
                        onClick = { set { it.withLook(look) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            StudioSwitchRow(
                title = stringResource(KMR.strings.motion_celebrate),
                subtitle = stringResource(KMR.strings.motion_celebrate_summary),
                checked = motion.celebrate,
                onChange = { on -> set { it.copy(celebrate = on) } },
            )
            StudioSwitchRow(
                title = stringResource(KMR.strings.motion_eggling),
                subtitle = stringResource(KMR.strings.motion_eggling_summary),
                checked = motion.egglingIdle,
                onChange = { on -> set { it.copy(egglingIdle = on) } },
            )
            StudioSwitchRow(
                title = stringResource(KMR.strings.motion_reveal),
                subtitle = stringResource(KMR.strings.motion_reveal_summary),
                checked = motion.themeReveal,
                onChange = { on -> set { it.copy(themeReveal = on) } },
            )
        }

        TryIt(motion)

        // Fine-tune: closed until asked for, so the screen stays simple
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                .clickable { fineTune = !fineTune }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(KMR.strings.motion_fine_tune),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(KMR.strings.motion_fine_tune_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (fineTune) {
                    Icons.Outlined.KeyboardArrowDown
                } else {
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = fineTune) {
            FineTune(motion = motion, changes = changes, set = ::set)
        }
    }
}

@Composable
private fun LookCard(look: EggikuMotionLook, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            )
            .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        DemoTile(
            demo = when (look) {
                EggikuMotionLook.SMOOTH -> Demo.SLIDE
                EggikuMotionLook.SNAPPY -> Demo.SNAP
                EggikuMotionLook.PLAYFUL -> Demo.PLAYFUL
                EggikuMotionLook.MINIMAL -> Demo.FADE
            },
            height = 92,
        )
        Row(
            modifier = Modifier.padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(look.title()),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            text = stringResource(look.line()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
            minLines = 2,
        )
    }
}

@Composable
private fun FineTune(motion: EggikuMotion, changes: Int, set: ((EggikuMotion) -> EggikuMotion) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(KMR.strings.motion_based_on, stringResource(motion.look.title())),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (changes == 0) {
                    stringResource(KMR.strings.motion_no_changes)
                } else {
                    stringResource(KMR.strings.motion_changes, changes)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (changes == 0) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            TextButton(onClick = { set { it.withLook(it.look) } }, enabled = changes > 0) {
                Text(stringResource(KMR.strings.motion_reset))
            }
        }

        val base = EggikuMotion.preset(motion.look)
        Group(KMR.strings.motion_group_moving) {
            ChoiceRow(
                title = KMR.strings.motion_row_screens,
                picked = motion.screen,
                base = base.screen,
                options = listOf(
                    Choice(EggikuScreenMotion.SLIDE, KMR.strings.motion_slide, Demo.SLIDE),
                    Choice(EggikuScreenMotion.FADE_RISE, KMR.strings.motion_fade, Demo.FLOAT),
                    Choice(EggikuScreenMotion.ZOOM, KMR.strings.motion_screens_zoom, Demo.ZOOM),
                    Choice(EggikuScreenMotion.SHARED, KMR.strings.motion_cover_flies, Demo.COVER),
                ),
                onPick = { v -> set { it.copy(screen = v) } },
            )
            ChoiceRow(
                title = KMR.strings.motion_row_tabs,
                picked = motion.tab,
                base = base.tab,
                options = listOf(
                    Choice(EggikuTabMotion.INSTANT, KMR.strings.motion_tabs_instant, Demo.INSTANT),
                    Choice(EggikuTabMotion.CROSSFADE, KMR.strings.motion_fade, Demo.FADE),
                    Choice(EggikuTabMotion.SLIDE, KMR.strings.motion_slide, Demo.SLIDE),
                    Choice(EggikuTabMotion.BOUNCE, KMR.strings.motion_tabs_bounce, Demo.BOUNCE),
                ),
                onPick = { v -> set { it.copy(tab = v) } },
            )
            ChoiceRow(
                title = KMR.strings.motion_row_taps,
                picked = motion.tap,
                base = base.tap,
                options = listOf(
                    Choice(EggikuTapMotion.RIPPLE, KMR.strings.motion_taps_ripple, Demo.RIPPLE),
                    Choice(EggikuTapMotion.GLOW, KMR.strings.motion_taps_glow, Demo.GLOW),
                    Choice(EggikuTapMotion.SPRING, KMR.strings.motion_list_squish, Demo.SQUISH),
                ),
                onPick = { v -> set { it.copy(tap = v) } },
            )
            ChoiceRow(
                title = KMR.strings.motion_row_sheets,
                picked = motion.sheet,
                base = base.sheet,
                options = listOf(
                    Choice(EggikuSheetMotion.SLIDE, KMR.strings.motion_sheets_slide, Demo.FLOAT),
                    Choice(EggikuSheetMotion.POP, KMR.strings.motion_sheets_pop, Demo.ZOOM),
                    Choice(EggikuSheetMotion.DROP, KMR.strings.motion_sheets_drop, Demo.DROP),
                ),
                onPick = { v -> set { it.copy(sheet = v) } },
            )
        }
        Group(KMR.strings.motion_group_lists) {
            ChoiceRow(
                title = KMR.strings.motion_row_list,
                picked = if (motion.list == EggikuListMotion.SQUISH) EggikuListMotion.OFF else motion.list,
                base = base.list,
                options = listOf(
                    Choice(EggikuListMotion.OFF, KMR.strings.motion_off, Demo.LIST_OFF),
                    Choice(EggikuListMotion.FADE, KMR.strings.motion_fade, Demo.LIST_FADE),
                    Choice(EggikuListMotion.CASCADE, KMR.strings.motion_list_cascade, Demo.CASCADE),
                ),
                onPick = { v -> set { it.copy(list = v) } },
            )
        }
        Group(KMR.strings.motion_group_reader) {
            ChoiceRow(
                title = KMR.strings.motion_pages,
                picked = motion.pageTurn,
                base = base.pageTurn,
                options = listOf(
                    Choice(EggikuPageTurn.SLIDE, KMR.strings.motion_slide, Demo.SLIDE),
                    Choice(EggikuPageTurn.CURL, KMR.strings.motion_pages_curl, Demo.CURL),
                    Choice(EggikuPageTurn.FLIP, KMR.strings.motion_pages_flip, Demo.FLIP),
                    Choice(EggikuPageTurn.FADE, KMR.strings.motion_fade, Demo.FADE),
                ),
                onPick = { v -> set { it.copy(pageTurn = v) } },
            )
            ChoiceRow(
                title = KMR.strings.motion_reader_menu,
                picked = motion.readerMenu,
                base = base.readerMenu,
                options = listOf(
                    Choice(EggikuReaderMenuMotion.SLIDE, KMR.strings.motion_slide, Demo.SLIDE),
                    Choice(EggikuReaderMenuMotion.FADE, KMR.strings.motion_fade, Demo.FADE),
                    Choice(EggikuReaderMenuMotion.FLOAT, KMR.strings.motion_reader_menu_float, Demo.FLOAT),
                ),
                onPick = { v -> set { it.copy(readerMenu = v) } },
            )
        }
        Group(KMR.strings.motion_group_celebrations) {
            ChoiceRow(
                title = KMR.strings.motion_row_badge,
                picked = motion.badge,
                base = base.badge,
                options = listOf(
                    Choice(EggikuBadgeMotion.CONFETTI, KMR.strings.motion_badges_confetti, Demo.CONFETTI),
                    Choice(EggikuBadgeMotion.SPOTLIGHT, KMR.strings.motion_badges_spotlight, Demo.SPOTLIGHT),
                    Choice(EggikuBadgeMotion.STAMP, KMR.strings.motion_badges_stamp, Demo.STAMP),
                ),
                onPick = { v -> set { it.copy(badge = v) } },
            )
            ChoiceRow(
                title = KMR.strings.motion_row_rank,
                picked = motion.rank,
                base = base.rank,
                options = listOf(
                    Choice(EggikuRankMotion.BURST, KMR.strings.motion_rank_burst, Demo.BURST),
                    Choice(EggikuRankMotion.CRACK, KMR.strings.motion_rank_crack, Demo.CRACK),
                ),
                onPick = { v -> set { it.copy(rank = v) } },
            )
        }
        Group(KMR.strings.motion_group_extras) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                StudioSwitchRow(
                    title = stringResource(KMR.strings.motion_haptics),
                    subtitle = stringResource(KMR.strings.motion_haptics_summary),
                    checked = motion.haptics,
                    onChange = { on -> set { it.copy(haptics = on) } },
                )
                StudioSwitchRow(
                    title = stringResource(KMR.strings.motion_reduce),
                    subtitle = stringResource(KMR.strings.motion_reduce_summary),
                    checked = motion.reduceMotion,
                    onChange = { on -> set { it.copy(reduceMotion = on) } },
                )
            }
        }
    }
}

@Composable
private fun Group(title: StringResource, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(title).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        content()
    }
}

private class Choice<T>(val value: T, val label: StringResource, val demo: Demo)

/** One part to tune: its name, then a tile for each choice playing that animation */
@Composable
private fun <T> ChoiceRow(title: StringResource, picked: T, base: T, options: List<Choice<T>>, onPick: (T) -> Unit) {
    val changed = picked != base
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (changed) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { option ->
                val on = option.value == picked
                val shape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (on) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                        .border(2.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
                        .clickable { onPick(option.value) }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    DemoTile(demo = option.demo, height = 56)
                    Text(
                        text = stringResource(option.label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

/** Try the dialog look and the celebrations before saving */
@Composable
private fun TryIt(motion: EggikuMotion) {
    var dialog by remember { mutableStateOf(false) }
    var celebration by remember { mutableStateOf<EggikuCelebrations.Event?>(null) }
    val badgeName = stringResource(KMR.strings.motion_try_badge_name)
    val rankName = stringResource(KMR.strings.motion_rank_up_line)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { dialog = true }, modifier = Modifier.weight(1f)) {
            Text(stringResource(KMR.strings.motion_try_dialog), maxLines = 1)
        }
        FilledTonalButton(
            onClick = { celebration = EggikuCelebrations.Event.Badge("🏆", badgeName) },
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(KMR.strings.motion_try_badge), maxLines = 1)
        }
        FilledTonalButton(
            onClick = { celebration = EggikuCelebrations.Event.RankUp(rankName) },
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(KMR.strings.motion_try_rank), maxLines = 1)
        }
    }
    if (dialog) {
        AlertDialog(
            onDismissRequest = { dialog = false },
            confirmButton = {
                FilledTonalButton(onClick = { dialog = false }) {
                    Text(stringResource(KMR.strings.motion_try_dialog_close))
                }
            },
            title = { Text(stringResource(KMR.strings.motion_try_dialog_title)) },
            text = { Text(stringResource(KMR.strings.motion_try_dialog_text)) },
        )
    }
    celebration?.let { event ->
        Dialog(
            onDismissRequest = { celebration = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { celebration = null },
            ) {
                EggikuCelebration(event = event, motion = motion)
            }
        }
    }
}

private fun EggikuMotionLook.title(): StringResource = when (this) {
    EggikuMotionLook.SMOOTH -> KMR.strings.motion_look_smooth
    EggikuMotionLook.SNAPPY -> KMR.strings.motion_look_snappy
    EggikuMotionLook.PLAYFUL -> KMR.strings.motion_look_playful
    EggikuMotionLook.MINIMAL -> KMR.strings.motion_look_minimal
}

private fun EggikuMotionLook.line(): StringResource = when (this) {
    EggikuMotionLook.SMOOTH -> KMR.strings.motion_look_smooth_line
    EggikuMotionLook.SNAPPY -> KMR.strings.motion_look_snappy_line
    EggikuMotionLook.PLAYFUL -> KMR.strings.motion_look_playful_line
    EggikuMotionLook.MINIMAL -> KMR.strings.motion_look_minimal_line
}

// ---------- The little looping previews ----------

private enum class Demo {
    SLIDE,
    SNAP,
    PLAYFUL,
    FADE,
    ZOOM,
    COVER,
    INSTANT,
    BOUNCE,
    RIPPLE,
    GLOW,
    SQUISH,
    LIST_OFF,
    LIST_FADE,
    CASCADE,
    CURL,
    FLIP,
    FLOAT,
    DROP,
    CONFETTI,
    SPOTLIGHT,
    STAMP,
    BURST,
    CRACK,
}

/** A small dark tile with a card moving the way [demo] does, over and over */
@Composable
private fun DemoTile(demo: Demo, height: Int) {
    val loop = rememberInfiniteTransition(label = "demo")
    val t by loop.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(LOOP_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "demoClock",
    )
    val accent = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.tertiary
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        drawDemo(demo, t, accent, second, ink)
    }
}

private const val LOOP_MILLIS = 2_400

private fun ease(x: Float) = FastOutSlowInEasing.transform(x.coerceIn(0f, 1f))

/** Goes a little past the end and settles back */
private fun overshoot(x: Float): Float {
    val p = x.coerceIn(0f, 1f) - 1f
    return 1f + 2.7f * p * p * p + 1.7f * p * p
}

private fun phase(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

private fun DrawScope.drawDemo(demo: Demo, t: Float, accent: Color, second: Color, ink: Color) {
    val pad = 8.dp.toPx()
    val card = Size(size.width - pad * 2, size.height - pad * 2)
    val radius = CornerRadius(6.dp.toPx())
    // Everything fades away at the end of each loop, then starts again
    val out = 1f - phase(t, 0.88f, 1f)

    fun cardAt(
        dx: Float = 0f,
        dy: Float = 0f,
        zoom: Float = 1f,
        scaleX: Float = 1f,
        alpha: Float = 1f,
        color: Color = accent,
    ) {
        withTransform({
            translate(dx, dy)
            scale(zoom * scaleX, zoom, Offset(size.width / 2, size.height / 2))
        }) {
            drawRoundRect(color.copy(alpha = (alpha * out).coerceIn(0f, 1f)), Offset(pad, pad), card, radius)
        }
    }

    fun bars(alphaOf: (Int) -> Float, riseOf: (Int) -> Float = { 0f }) {
        val h = (card.height - 2 * 4.dp.toPx()) / 3f
        repeat(3) { i ->
            val a = (alphaOf(i) * out).coerceIn(0f, 1f)
            drawRoundRect(
                accent.copy(alpha = a),
                Offset(pad, pad + i * (h + 4.dp.toPx()) + riseOf(i)),
                Size(card.width, h),
                CornerRadius(3.dp.toPx()),
            )
        }
    }

    when (demo) {
        Demo.SLIDE -> cardAt(dx = (1f - ease(phase(t, 0f, 0.32f))) * size.width)
        Demo.SNAP -> cardAt(dx = (1f - ease(phase(t, 0f, 0.12f))) * size.width)
        Demo.PLAYFUL -> {
            cardAt(dy = (1f - overshoot(phase(t, 0f, 0.4f))) * size.height)
            listOf(0.2f, 0.5f, 0.75f).forEachIndexed { i, x ->
                val p = phase(t, 0.3f + i * 0.05f, 0.85f)
                if (p > 0f && p < 1f) {
                    drawCircle(
                        listOf(second, ink, accent)[i].copy(alpha = out),
                        3.dp.toPx(),
                        Offset(size.width * x, p * size.height),
                    )
                }
            }
        }
        Demo.FADE -> cardAt(alpha = ease(phase(t, 0f, 0.35f)))
        Demo.ZOOM -> {
            val p = ease(phase(t, 0f, 0.32f))
            cardAt(zoom = 0.4f + 0.6f * p, alpha = p)
        }
        Demo.COVER -> {
            val p = ease(phase(t, 0.05f, 0.45f))
            cardAt(dx = -(1f - p) * size.width * 0.3f, dy = (1f - p) * size.height * 0.3f, zoom = 0.35f + 0.65f * p)
        }
        Demo.INSTANT -> if (t > 0.4f) cardAt()
        Demo.BOUNCE -> cardAt(scaleX = 0.2f + 0.8f * overshoot(phase(t, 0f, 0.4f)))
        Demo.RIPPLE, Demo.GLOW -> {
            cardAt(alpha = 0.35f)
            val p = phase(t, 0.15f, 0.7f)
            if (p in 0.001f..0.999f) {
                val center = Offset(size.width / 2, size.height / 2)
                val r = size.width * 0.6f * ease(p)
                val color = if (demo == Demo.GLOW) accent else ink
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(color.copy(alpha = 0.6f * (1f - p)), Color.Transparent),
                        center,
                        r.coerceAtLeast(1f),
                    ),
                    radius = r.coerceAtLeast(1f),
                    center = center,
                )
            }
        }
        Demo.SQUISH -> {
            val down = phase(t, 0.2f, 0.28f)
            val up = phase(t, 0.32f, 0.6f)
            val s = if (up > 0f) 0.86f + 0.14f * overshoot(up) else 1f - 0.14f * down
            cardAt(zoom = s)
        }
        Demo.LIST_OFF -> bars(alphaOf = { 1f })
        Demo.LIST_FADE -> bars(alphaOf = { ease(phase(t, 0f, 0.3f)) })
        Demo.CASCADE -> {
            val rise = 8.dp.toPx()
            bars(
                alphaOf = { i -> ease(phase(t, i * 0.08f, i * 0.08f + 0.3f)) },
                riseOf = { i -> (1f - ease(phase(t, i * 0.08f, i * 0.08f + 0.3f))) * rise },
            )
        }
        Demo.CURL -> {
            // The page lifts off its left edge and turns over
            val angle = ease(phase(t, 0.2f, 0.6f)) * 95f
            val squeeze = cos(angle * PI.toFloat() / 180f).coerceAtLeast(0f)
            cardAt(alpha = 0.35f, color = second)
            withTransform({ scale(squeeze, 1f, Offset(pad, size.height / 2)) }) {
                drawRoundRect(accent.copy(alpha = out * (1f - angle / 200f)), Offset(pad, pad), card, radius)
            }
        }
        Demo.FLIP -> {
            val angle = ease(phase(t, 0.2f, 0.55f)) * 180f
            val squeeze = abs(cos(angle * PI.toFloat() / 180f))
            cardAt(scaleX = squeeze.coerceAtLeast(0.02f), color = if (angle < 90f) accent else second)
        }
        Demo.FLOAT -> {
            val p = ease(phase(t, 0f, 0.35f))
            cardAt(dy = (1f - p) * size.height * 0.3f, alpha = p)
        }
        Demo.DROP -> cardAt(dy = -(1f - overshoot(phase(t, 0f, 0.4f))) * size.height)
        Demo.CONFETTI -> {
            val colors = listOf(accent, second, ink, accent, second)
            repeat(5) { i ->
                val p = phase(t, i * 0.06f, 0.75f + i * 0.03f)
                if (p > 0f && p < 1f) {
                    val x = size.width * (0.15f + 0.17f * i) + sin(p * 9f + i) * 4.dp.toPx()
                    withTransform({ rotate(p * 360f * (if (i % 2 == 0) 1 else -1), Offset(x, p * size.height)) }) {
                        drawRect(
                            colors[i].copy(alpha = out),
                            Offset(x - 3.dp.toPx(), p * size.height),
                            Size(6.dp.toPx(), 3.dp.toPx()),
                        )
                    }
                }
            }
        }
        Demo.SPOTLIGHT -> {
            cardAt()
            val x = size.width * (0.1f + 0.4f * ease(phase(t, 0.05f, 0.6f)))
            drawRect(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f * out)),
                    Offset(x, size.height / 2),
                    size.height * 0.6f,
                ),
            )
        }
        Demo.STAMP -> {
            val p = phase(t, 0f, 0.25f)
            val s = 2.4f - 1.4f * overshoot(p)
            withTransform({ rotate(-6f * p, Offset(size.width / 2, size.height / 2)) }) {
                cardAt(zoom = s, alpha = ease(p * 2f))
            }
        }
        Demo.BURST -> {
            val p = ease(phase(t, 0.05f, 0.7f))
            val center = Offset(size.width / 2, size.height / 2)
            drawCircle(
                accent.copy(alpha = (1f - p) * out),
                size.height * 0.1f + p * size.width * 0.5f,
                center,
                style = Stroke(3.dp.toPx()),
            )
            repeat(8) { i ->
                val a = i * PI.toFloat() / 4f
                val long = p * size.width * 0.45f
                drawLine(
                    second.copy(alpha = (1f - p) * out),
                    center + Offset(cos(a) * long * 0.4f, sin(a) * long * 0.4f),
                    center + Offset(cos(a) * long, sin(a) * long),
                    2.dp.toPx(),
                )
            }
        }
        Demo.CRACK -> {
            val p = ease(phase(t, 0.3f, 0.6f))
            val shake = if (t < 0.3f) sin(t * 120f) * 2.dp.toPx() * (t / 0.3f) else 0f
            val w = size.height * 0.55f
            val h = size.height * 0.7f
            val left = size.width / 2 - w / 2 + shake
            val top = size.height / 2 - h / 2
            val shell = Color(0xFFF7EEDC).copy(alpha = out)
            val unit = 1.dp.toPx()
            withTransform({
                translate(-p * 6 * unit, -p * 8 * unit)
                rotate(-p * 25f, Offset(size.width / 2, size.height / 2))
            }) {
                drawArc(shell, 180f, 180f, true, Offset(left, top), Size(w, h))
            }
            withTransform({ translate(p * 4 * unit, p * 4 * unit) }) {
                drawArc(shell, 0f, 180f, true, Offset(left, top + 2.dp.toPx()), Size(w, h))
            }
        }
    }
}
// KMK <--

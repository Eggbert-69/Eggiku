package eu.kanade.presentation.more.settings.screen.appearance.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import tachiyomi.presentation.core.components.material.EggikuBounce
import tachiyomi.presentation.core.components.material.EggikuListMotion
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuMotionSpeed
import tachiyomi.presentation.core.components.material.EggikuPageTurn
import tachiyomi.presentation.core.components.material.EggikuRankMotion
import tachiyomi.presentation.core.components.material.EggikuReaderMenuMotion
import tachiyomi.presentation.core.components.material.EggikuScreenMotion
import tachiyomi.presentation.core.components.material.EggikuSheetMotion
import tachiyomi.presentation.core.components.material.EggikuTabMotion
import tachiyomi.presentation.core.components.material.EggikuTapMotion
import tachiyomi.presentation.core.components.material.eggikuListItem
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/**
 * Motion tab of the theme customizer: every animation choice, with a little playground at the top
 * to try taps, covers, dialogs and celebrations before saving
 */
@Composable
internal fun EggikuMotionSection(
    style: StyleDraft,
    onChange: ((StyleDraft) -> StyleDraft) -> Unit,
) {
    val motion = style.motion
    fun set(change: (EggikuMotion) -> EggikuMotion) = onChange { it.copy(motion = change(it.motion)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        MotionPlayground(motion)

        MotionChoice(
            title = KMR.strings.motion_speed,
            options = EggikuMotionSpeed.entries,
            selected = motion.speed,
            label = {
                when (it) {
                    EggikuMotionSpeed.RELAXED -> KMR.strings.motion_speed_relaxed
                    EggikuMotionSpeed.NORMAL -> KMR.strings.motion_speed_normal
                    EggikuMotionSpeed.QUICK -> KMR.strings.motion_speed_quick
                    EggikuMotionSpeed.INSTANT -> KMR.strings.motion_speed_instant
                }
            },
            summary = KMR.strings.motion_speed_summary,
            onSelect = { speed -> set { it.copy(speed = speed) } },
        )
        MotionChoice(
            title = KMR.strings.motion_bounce,
            options = EggikuBounce.entries,
            selected = motion.bounce,
            label = {
                when (it) {
                    EggikuBounce.CALM -> KMR.strings.motion_bounce_calm
                    EggikuBounce.SPRINGY -> KMR.strings.motion_bounce_springy
                    EggikuBounce.EXTRA -> KMR.strings.motion_bounce_extra
                }
            },
            summary = null,
            onSelect = { bounce -> set { it.copy(bounce = bounce) } },
        )
        StudioSwitchRow(
            title = stringResource(KMR.strings.motion_reduce),
            subtitle = stringResource(KMR.strings.motion_reduce_summary),
            checked = motion.reduceMotion,
            onChange = { on -> set { it.copy(reduceMotion = on) } },
        )

        MotionChoice(
            title = KMR.strings.motion_screens,
            options = EggikuScreenMotion.entries,
            selected = motion.screen,
            label = {
                when (it) {
                    EggikuScreenMotion.SLIDE -> KMR.strings.motion_slide
                    EggikuScreenMotion.FADE_RISE -> KMR.strings.motion_screens_rise
                    EggikuScreenMotion.ZOOM -> KMR.strings.motion_screens_zoom
                    EggikuScreenMotion.SHARED -> KMR.strings.motion_screens_shared
                }
            },
            summary = when (motion.screen) {
                EggikuScreenMotion.SLIDE -> KMR.strings.motion_screens_slide_summary
                EggikuScreenMotion.FADE_RISE -> KMR.strings.motion_screens_rise_summary
                EggikuScreenMotion.ZOOM -> KMR.strings.motion_screens_zoom_summary
                EggikuScreenMotion.SHARED -> KMR.strings.motion_screens_shared_summary
            },
            onSelect = { screen -> set { it.copy(screen = screen) } },
        )
        MotionChoice(
            title = KMR.strings.motion_tabs,
            options = EggikuTabMotion.entries,
            selected = motion.tab,
            label = {
                when (it) {
                    EggikuTabMotion.INSTANT -> KMR.strings.motion_tabs_instant
                    EggikuTabMotion.CROSSFADE -> KMR.strings.motion_fade
                    EggikuTabMotion.SLIDE -> KMR.strings.motion_slide
                    EggikuTabMotion.BOUNCE -> KMR.strings.motion_tabs_bounce
                }
            },
            summary = if (motion.tab == EggikuTabMotion.BOUNCE) KMR.strings.motion_tabs_bounce_summary else null,
            onSelect = { tab -> set { it.copy(tab = tab) } },
        )
        MotionChoice(
            title = KMR.strings.motion_list,
            options = EggikuListMotion.entries,
            selected = motion.list,
            label = {
                when (it) {
                    EggikuListMotion.CASCADE -> KMR.strings.motion_list_cascade
                    EggikuListMotion.FADE -> KMR.strings.motion_fade
                    EggikuListMotion.SQUISH -> KMR.strings.motion_list_squish
                    EggikuListMotion.OFF -> KMR.strings.motion_off
                }
            },
            summary = KMR.strings.motion_list_summary,
            onSelect = { list -> set { it.copy(list = list) } },
        )
        MotionChoice(
            title = KMR.strings.motion_taps,
            options = EggikuTapMotion.entries,
            selected = motion.tap,
            label = {
                when (it) {
                    EggikuTapMotion.SPRING -> KMR.strings.motion_taps_spring
                    EggikuTapMotion.RIPPLE -> KMR.strings.motion_taps_ripple
                    EggikuTapMotion.GLOW -> KMR.strings.motion_taps_glow
                }
            },
            summary = KMR.strings.motion_taps_summary,
            onSelect = { tap -> set { it.copy(tap = tap) } },
        )
        StudioSwitchRow(
            title = stringResource(KMR.strings.motion_haptics),
            subtitle = stringResource(KMR.strings.motion_haptics_summary),
            checked = motion.haptics,
            onChange = { on -> set { it.copy(haptics = on) } },
        )
        MotionChoice(
            title = KMR.strings.motion_sheets,
            options = EggikuSheetMotion.entries,
            selected = motion.sheet,
            label = {
                when (it) {
                    EggikuSheetMotion.SLIDE -> KMR.strings.motion_sheets_slide
                    EggikuSheetMotion.POP -> KMR.strings.motion_sheets_pop
                    EggikuSheetMotion.DROP -> KMR.strings.motion_sheets_drop
                }
            },
            summary = null,
            onSelect = { sheet -> set { it.copy(sheet = sheet) } },
        )
        MotionChoice(
            title = KMR.strings.motion_pages,
            options = EggikuPageTurn.entries,
            selected = motion.pageTurn,
            label = {
                when (it) {
                    EggikuPageTurn.SLIDE -> KMR.strings.motion_slide
                    EggikuPageTurn.CURL -> KMR.strings.motion_pages_curl
                    EggikuPageTurn.FLIP -> KMR.strings.motion_pages_flip
                    EggikuPageTurn.FADE -> KMR.strings.motion_fade
                }
            },
            summary = KMR.strings.motion_pages_summary,
            onSelect = { turn -> set { it.copy(pageTurn = turn) } },
        )
        MotionChoice(
            title = KMR.strings.motion_reader_menu,
            options = EggikuReaderMenuMotion.entries,
            selected = motion.readerMenu,
            label = {
                when (it) {
                    EggikuReaderMenuMotion.SLIDE -> KMR.strings.motion_slide
                    EggikuReaderMenuMotion.FADE -> KMR.strings.motion_fade
                    EggikuReaderMenuMotion.FLOAT -> KMR.strings.motion_reader_menu_float
                }
            },
            summary = null,
            onSelect = { menu -> set { it.copy(readerMenu = menu) } },
        )
        MotionChoice(
            title = KMR.strings.motion_badges,
            options = EggikuBadgeMotion.entries,
            selected = motion.badge,
            label = {
                when (it) {
                    EggikuBadgeMotion.CONFETTI -> KMR.strings.motion_badges_confetti
                    EggikuBadgeMotion.SPOTLIGHT -> KMR.strings.motion_badges_spotlight
                    EggikuBadgeMotion.STAMP -> KMR.strings.motion_badges_stamp
                }
            },
            summary = null,
            onSelect = { badge -> set { it.copy(badge = badge) } },
        )
        MotionChoice(
            title = KMR.strings.motion_rank,
            options = EggikuRankMotion.entries,
            selected = motion.rank,
            label = {
                when (it) {
                    EggikuRankMotion.BURST -> KMR.strings.motion_rank_burst
                    EggikuRankMotion.CRACK -> KMR.strings.motion_rank_crack
                }
            },
            summary = null,
            onSelect = { rank -> set { it.copy(rank = rank) } },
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
}

/** A label, a row of choices, and a line about the one picked */
@Composable
private fun <T> MotionChoice(
    title: StringResource,
    options: List<T>,
    selected: T,
    label: (T) -> StringResource,
    summary: StringResource?,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StudioLabel(stringResource(title))
        StudioSegmented(
            options = options,
            selected = selected,
            label = { stringResource(label(it)) },
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
        summary?.let {
            Text(
                text = stringResource(it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** Try the picks before saving: a tile to tap, covers that arrive, a dialog and the celebrations */
@Composable
private fun MotionPlayground(motion: EggikuMotion) {
    var replay by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf(false) }
    var celebration by remember { mutableStateOf<EggikuCelebrations.Event?>(null) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StudioLabel(stringResource(KMR.strings.motion_try_it))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Taps: uses the tap look you picked (the preview around this tab runs on your picks)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { replay++ },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(KMR.strings.motion_tap_me), style = MaterialTheme.typography.labelLarge)
            }
            // Covers arriving, replayed with each tap on the tile
            key(replay) {
                Row(
                    modifier = Modifier.weight(1.4f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(DEMO_COVERS) { i ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(2f / 3f)
                                .eggikuListItem()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (i % 2 == 0) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    },
                                ),
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { dialog = true }, modifier = Modifier.weight(1f)) {
                Text(stringResource(KMR.strings.motion_try_dialog), maxLines = 1)
            }
            val badgeName = stringResource(KMR.strings.motion_try_badge_name)
            FilledTonalButton(
                onClick = { celebration = EggikuCelebrations.Event.Badge("🏆", badgeName) },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(KMR.strings.motion_try_badge), maxLines = 1)
            }
            val rankName = stringResource(KMR.strings.motion_rank_up_line)
            FilledTonalButton(
                onClick = { celebration = EggikuCelebrations.Event.RankUp(rankName) },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(KMR.strings.motion_try_rank), maxLines = 1)
            }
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

private const val DEMO_COVERS = 4
// KMK <--

package eu.kanade.presentation.reader.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.util.system.hasDisplayCutout
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

private val themes = listOf(
    MR.strings.black_background to 1,
    MR.strings.gray_background to 2,
    MR.strings.white_background to 0,
    MR.strings.automatic_background to 3,
    // KMK -->
    KMR.strings.reader_background_theme to 4,
    // KMK <--
)

private val flashColors = listOf(
    MR.strings.pref_flash_style_black to ReaderPreferences.FlashColor.BLACK,
    MR.strings.pref_flash_style_white to ReaderPreferences.FlashColor.WHITE,
    MR.strings.pref_flash_style_white_black to ReaderPreferences.FlashColor.WHITE_BLACK,
)

// KMK -->
/** "30 sec" or "2 min" */
@Composable
internal fun eggikuIdleCutoffLabel(seconds: Int): String = if (seconds < 60) {
    stringResource(KMR.strings.eggiku_idle_cutoff_seconds, seconds)
} else {
    stringResource(KMR.strings.eggiku_idle_cutoff_minutes, seconds / 60)
}
// KMK <--

@Composable
internal fun GeneralPage(screenModel: ReaderSettingsScreenModel) {
    val readerTheme by screenModel.preferences.readerTheme().collectAsState()

    val flashPageState by screenModel.preferences.flashOnPageChange().collectAsState()

    val flashMillisPref = screenModel.preferences.flashDurationMillis()
    val flashMillis by flashMillisPref.collectAsState()

    val flashIntervalPref = screenModel.preferences.flashPageInterval()
    val flashInterval by flashIntervalPref.collectAsState()

    val flashColorPref = screenModel.preferences.flashColor()
    val flashColor by flashColorPref.collectAsState()

    SettingsChipRow(MR.strings.pref_reader_theme) {
        themes.map { (labelRes, value) ->
            FilterChip(
                selected = readerTheme == value,
                onClick = { screenModel.preferences.readerTheme().set(value) },
                label = { Text(stringResource(labelRes)) },
            )
        }
    }

    CheckboxItem(
        label = stringResource(MR.strings.pref_show_page_number),
        pref = screenModel.preferences.showPageNumber(),
    )

    // KMK -->
    CheckboxItem(
        label = stringResource(KMR.strings.eggiku_one_hand_mode),
        pref = screenModel.preferences.eggikuOneHandMode(),
    )
    CheckboxItem(
        label = stringResource(KMR.strings.eggiku_skip_warning),
        pref = screenModel.preferences.eggikuSkipWarning(),
    )
    CheckboxItem(
        label = stringResource(KMR.strings.eggiku_edge_glow),
        pref = screenModel.preferences.eggikuEdgeGlow(),
    )
    CheckboxItem(
        label = stringResource(KMR.strings.eggiku_page_tint),
        pref = screenModel.preferences.eggikuPageTint(),
    )
    val tiltSpeed by screenModel.preferences.eggikuTiltSpeed().collectAsState()
    SettingsChipRow(KMR.strings.tilt_scroll_speed) {
        listOf(
            KMR.strings.tilt_speed_gentle to 1,
            KMR.strings.tilt_speed_normal to 2,
            KMR.strings.tilt_speed_fast to 3,
        ).map { (labelRes, value) ->
            FilterChip(
                selected = tiltSpeed == value,
                onClick = { screenModel.preferences.eggikuTiltSpeed().set(value) },
                label = { Text(stringResource(labelRes)) },
            )
        }
    }
    CheckboxItem(
        label = stringResource(KMR.strings.eggiku_hold_to_peek),
        pref = screenModel.preferences.eggikuHoldToPeek(),
    )
    val haptics by screenModel.preferences.eggikuPageHaptics().collectAsState()
    SettingsChipRow(KMR.strings.eggiku_page_haptics) {
        listOf(
            KMR.strings.eggiku_off to 0,
            KMR.strings.eggiku_haptics_light to 1,
            KMR.strings.eggiku_haptics_medium to 2,
            KMR.strings.eggiku_haptics_strong to 3,
        ).map { (labelRes, value) ->
            FilterChip(
                selected = haptics == value,
                onClick = { screenModel.preferences.eggikuPageHaptics().set(value) },
                label = { Text(stringResource(labelRes)) },
            )
        }
    }
    val idleCutoff by screenModel.preferences.eggikuIdleCutoffSeconds().collectAsState()
    SettingsChipRow(KMR.strings.eggiku_idle_cutoff) {
        listOf(30, 60, 120, 300, 0).map { seconds ->
            FilterChip(
                selected = idleCutoff == seconds,
                onClick = { screenModel.preferences.eggikuIdleCutoffSeconds().set(seconds) },
                label = {
                    Text(
                        if (seconds == 0) {
                            stringResource(KMR.strings.eggiku_off)
                        } else {
                            eggikuIdleCutoffLabel(seconds)
                        },
                    )
                },
            )
        }
    }
    // KMK <--

    // SY -->
    val forceHorizontalSeekbar by screenModel.preferences.forceHorizontalSeekbar().collectAsState()
    CheckboxItem(
        label = stringResource(SYMR.strings.pref_force_horz_seekbar),
        pref = screenModel.preferences.forceHorizontalSeekbar(),
    )

    if (!forceHorizontalSeekbar) {
        CheckboxItem(
            label = stringResource(SYMR.strings.pref_show_vert_seekbar_landscape),
            pref = screenModel.preferences.landscapeVerticalSeekbar(),
        )

        CheckboxItem(
            label = stringResource(SYMR.strings.pref_left_handed_vertical_seekbar),
            pref = screenModel.preferences.leftVerticalSeekbar(),
        )
    }
    // SY <--

    CheckboxItem(
        label = stringResource(MR.strings.pref_fullscreen),
        pref = screenModel.preferences.fullscreen(),
    )

    val isFullscreen by screenModel.preferences.fullscreen().collectAsState()
    if (LocalActivity.current?.hasDisplayCutout() == true && isFullscreen) {
        CheckboxItem(
            label = stringResource(MR.strings.pref_cutout_short),
            pref = screenModel.preferences.drawUnderCutout(),
        )
    }

    CheckboxItem(
        label = stringResource(MR.strings.pref_keep_screen_on),
        pref = screenModel.preferences.keepScreenOn(),
    )

    CheckboxItem(
        label = stringResource(MR.strings.pref_read_with_long_tap),
        pref = screenModel.preferences.readWithLongTap(),
    )

    CheckboxItem(
        label = stringResource(MR.strings.pref_always_show_chapter_transition),
        pref = screenModel.preferences.alwaysShowChapterTransition(),
    )

    // SY -->
    /*CheckboxItem(
        label = stringResource(MR.strings.pref_page_transitions),
        pref = screenModel.preferences.pageTransitions(),
    ) SY <-- */

    CheckboxItem(
        label = stringResource(MR.strings.pref_flash_page),
        pref = screenModel.preferences.flashOnPageChange(),
    )

    if (flashPageState) {
        SliderItem(
            value = flashMillis / ReaderPreferences.MILLI_CONVERSION,
            valueRange = 1..15,
            label = stringResource(MR.strings.pref_flash_duration),
            valueString = stringResource(MR.strings.pref_flash_duration_summary, flashMillis),
            onChange = { flashMillisPref.set(it * ReaderPreferences.MILLI_CONVERSION) },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        SliderItem(
            value = flashInterval,
            valueRange = 1..10,
            label = stringResource(MR.strings.pref_flash_page_interval),
            valueString = pluralStringResource(MR.plurals.pref_pages, flashInterval, flashInterval),
            onChange = {
                flashIntervalPref.set(it)
            },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        SettingsChipRow(MR.strings.pref_flash_with) {
            flashColors.map { (labelRes, value) ->
                FilterChip(
                    selected = flashColor == value,
                    onClick = { flashColorPref.set(value) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
    }

    // SY -->
    CheckboxItem(
        label = stringResource(SYMR.strings.auto_webtoon_mode),
        pref = screenModel.preferences.useAutoWebtoon(),
    )
    // SY <--
}

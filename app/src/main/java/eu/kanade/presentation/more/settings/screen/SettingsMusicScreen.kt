package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.music.EggikuPlaylistDialog
import eu.kanade.tachiyomi.data.music.EggikuAudioOutput
import eu.kanade.tachiyomi.data.music.EggikuMusic
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

/** Eggiku: Settings → Music */
object SettingsMusicScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsMusicScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = KMR.strings.pref_category_music

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val preferences = remember { Injekt.get<EggikuMusicPreferences>() }

        // Notification access can change in system settings, so check again whenever we come back
        var hasAccess by remember { mutableStateOf(EggikuMusic.isAccessGranted(context)) }
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    hasAccess = EggikuMusic.isAccessGranted(context)
                    EggikuMusic.recheckAccess(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        return listOf(
            getAccessGroup(hasAccess),
            getPlayerGroup(preferences),
            getAudioOutputGroup(preferences),
            getCategoryPlaylistsGroup(preferences),
        )
    }

    @Composable
    private fun getAccessGroup(hasAccess: Boolean): Preference.PreferenceGroup {
        val context = LocalContext.current
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.music_access_group),
            preferenceItems = listOf(
                if (hasAccess) {
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(KMR.strings.music_access_on),
                        subtitle = stringResource(KMR.strings.music_access_on_summary),
                        onClick = { context.startActivity(EggikuMusic.accessSettingsIntent()) },
                    )
                } else {
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(KMR.strings.music_access_off),
                        subtitle = stringResource(KMR.strings.music_access_off_summary),
                        onClick = { context.startActivity(EggikuMusic.accessSettingsIntent()) },
                    )
                },
                Preference.PreferenceItem.InfoPreference(stringResource(KMR.strings.music_access_note)),
            ).toImmutableList(),
        )
    }

    @Composable
    private fun getPlayerGroup(preferences: EggikuMusicPreferences): Preference.PreferenceGroup {
        val miniPlayer by preferences.miniPlayer().collectPrefAsState()
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.music_player_group),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.miniPlayer(),
                    title = stringResource(KMR.strings.pref_music_mini_player),
                    subtitle = stringResource(KMR.strings.pref_music_mini_player_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.pauseWhenLeavingReader(),
                    title = stringResource(KMR.strings.pref_music_pause_on_leave),
                    subtitle = stringResource(KMR.strings.pref_music_pause_on_leave_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.fadeOutAfter30Minutes(),
                    title = stringResource(KMR.strings.pref_music_fade_out),
                    subtitle = stringResource(KMR.strings.pref_music_fade_out_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.bounceWhenSettling(),
                    title = stringResource(KMR.strings.pref_music_bounce),
                    subtitle = stringResource(KMR.strings.pref_music_bounce_summary),
                    enabled = miniPlayer,
                ),
                // KMK -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.alwaysShowPlayer(),
                    title = stringResource(KMR.strings.pref_music_always_show),
                    subtitle = stringResource(KMR.strings.pref_music_always_show_summary),
                    enabled = miniPlayer,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = preferences.capsulePosition(),
                    entries = persistentMapOf(
                        "BOTTOM_CENTER" to stringResource(KMR.strings.music_position_bottom_center),
                        "BOTTOM_START" to stringResource(KMR.strings.music_position_bottom_start),
                        "BOTTOM_END" to stringResource(KMR.strings.music_position_bottom_end),
                        "TOP_CENTER" to stringResource(KMR.strings.music_position_top_center),
                        "TOP_START" to stringResource(KMR.strings.music_position_top_start),
                        "TOP_END" to stringResource(KMR.strings.music_position_top_end),
                    ),
                    title = stringResource(KMR.strings.pref_music_position),
                    subtitleProvider = { value, entries ->
                        stringResource(KMR.strings.pref_music_position_summary, entries[value].orEmpty())
                    },
                    enabled = miniPlayer,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.artTint(),
                    title = stringResource(KMR.strings.pref_music_art_tint),
                    subtitle = stringResource(KMR.strings.pref_music_art_tint_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.tabBar(),
                    title = stringResource(KMR.strings.pref_music_tab_bar),
                    subtitle = stringResource(KMR.strings.pref_music_tab_bar_summary),
                ),
                // KMK <--
            ).toImmutableList(),
        )
    }

    @Composable
    private fun getAudioOutputGroup(preferences: EggikuMusicPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.audio_output_group),
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(KMR.strings.audio_output),
                    subtitle = stringResource(KMR.strings.audio_output_summary),
                    onClick = {
                        if (!EggikuAudioOutput.show(context)) context.toast(KMR.strings.audio_output_unavailable)
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.audioOutputButton(),
                    title = stringResource(KMR.strings.pref_audio_output_button),
                    subtitle = stringResource(KMR.strings.pref_audio_output_button_summary),
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(KMR.strings.audio_output_bluetooth_settings),
                    subtitle = stringResource(KMR.strings.audio_output_bluetooth_settings_summary),
                    onClick = {
                        if (!EggikuAudioOutput.openBluetoothSettings(context)) {
                            context.toast(KMR.strings.audio_output_unavailable)
                        }
                    },
                ),
            ).toImmutableList(),
        )
    }

    @Composable
    private fun getCategoryPlaylistsGroup(preferences: EggikuMusicPreferences): Preference.PreferenceGroup {
        val categories by remember { Injekt.get<GetCategories>().subscribe() }.collectAsState(emptyList())
        val entries by preferences.categoryPlaylists().collectPrefAsState()
        val playlists = remember(entries) { EggikuMusicPreferences.parseCategoryPlaylists(entries) }
        var editing by remember { mutableStateOf<String?>(null) }

        editing?.let { name ->
            EggikuPlaylistDialog(
                title = stringResource(KMR.strings.music_category_playlist_title, name),
                initialUrl = playlists[name].orEmpty(),
                onDismiss = { editing = null },
                onSave = { preferences.setCategoryPlaylist(name, it) },
            )
        }

        val items = categories
            .filterNot { it.isSystemCategory }
            .map { category ->
                Preference.PreferenceItem.TextPreference(
                    title = category.name,
                    subtitle = playlists[category.name] ?: stringResource(KMR.strings.music_no_playlist),
                    onClick = { editing = category.name },
                )
            }
            .ifEmpty {
                listOf(Preference.PreferenceItem.InfoPreference(stringResource(KMR.strings.music_no_categories)))
            }

        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.music_category_playlists_group),
            preferenceItems = (
                listOf(Preference.PreferenceItem.InfoPreference(stringResource(KMR.strings.music_category_playlists_note))) +
                    items
                ).toImmutableList(),
        )
    }
}
// KMK <--

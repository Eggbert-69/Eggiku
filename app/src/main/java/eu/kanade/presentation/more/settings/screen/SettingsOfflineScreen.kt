package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.data.offline.EggikuOffline
import eu.kanade.tachiyomi.ui.home.HomeScreen
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.util.lang.launchUI
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

/** Eggiku: Settings → Offline mode */
object SettingsOfflineScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsOfflineScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = KMR.strings.offline_settings

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val low by EggikuOffline.lowWarning().collectPrefAsState()
        return listOf(
            Preference.PreferenceItem.ListPreference(
                preference = EggikuOffline.mode(),
                entries = persistentMapOf(
                    EggikuOffline.Mode.ASK to stringResource(KMR.strings.offline_mode_ask),
                    EggikuOffline.Mode.SWITCH to stringResource(KMR.strings.offline_mode_switch),
                    EggikuOffline.Mode.NEVER to stringResource(KMR.strings.offline_mode_never),
                ),
                title = stringResource(KMR.strings.offline_pref_mode),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = EggikuOffline.slowAsOffline(),
                title = stringResource(KMR.strings.offline_pref_slow),
                subtitle = stringResource(KMR.strings.offline_pref_slow_summary),
            ),
            Preference.PreferenceGroup(
                title = stringResource(KMR.strings.offline_shelf_title),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = EggikuOffline.showSleeping(),
                        title = stringResource(KMR.strings.offline_pref_sleeping),
                        subtitle = stringResource(KMR.strings.offline_pref_sleeping_summary),
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        value = low,
                        valueRange = 1..10,
                        title = stringResource(KMR.strings.offline_pref_low),
                        subtitle = stringResource(KMR.strings.offline_pref_low_summary),
                        valueString = low.toString(),
                        onValueChanged = { EggikuOffline.lowWarning().set(it) },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = EggikuOffline.topUpOnReturn(),
                        title = stringResource(KMR.strings.offline_pref_top_up),
                        subtitle = stringResource(KMR.strings.offline_pref_top_up_summary),
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(KMR.strings.offline_pref_open_now),
                        subtitle = stringResource(KMR.strings.offline_pref_open_now_summary),
                        onClick = {
                            EggikuOffline.openShelf()
                            navigator.popUntilRoot()
                            // The settings screen goes away right after, so not its own scope
                            launchUI { HomeScreen.openTab(HomeScreen.Tab.Library()) }
                        },
                    ),
                ).toImmutableList(),
            ),
            Preference.PreferenceItem.InfoPreference(stringResource(KMR.strings.offline_pref_note)),
        )
    }
}
// KMK <--

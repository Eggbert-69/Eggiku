package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.data.notification.EggikuMorningWorker
import eu.kanade.tachiyomi.data.notification.EggikuNotify
import eu.kanade.tachiyomi.data.notification.EggikuNotify.CategoryMode
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

/** Eggiku: Settings → Notifications */
object SettingsNotificationsScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsNotificationsScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = KMR.strings.notify_settings

    @Composable
    override fun getPreferences(): List<Preference> = listOf(
        getStyleGroup(),
        getQuietGroup(),
        getCategoryGroup(),
        getExtrasGroup(),
    )

    @Composable
    private fun getStyleGroup(): Preference.PreferenceGroup = Preference.PreferenceGroup(
        title = stringResource(KMR.strings.notify_group_style),
        preferenceItems = listOf(
            Preference.PreferenceItem.ListPreference(
                preference = EggikuNotify.style(),
                entries = persistentMapOf(
                    EggikuNotify.Style.MINIMAL to stringResource(KMR.strings.notify_style_minimal),
                    EggikuNotify.Style.DETAILED to stringResource(KMR.strings.notify_style_detailed),
                    EggikuNotify.Style.BIG_PICTURE to stringResource(KMR.strings.notify_style_big),
                ),
                title = stringResource(KMR.strings.notify_style),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = EggikuNotify.matchTheme(),
                title = stringResource(KMR.strings.notify_match_theme),
                subtitle = stringResource(KMR.strings.notify_match_theme_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = EggikuNotify.groupUpdates(),
                title = stringResource(KMR.strings.notify_group_updates),
                subtitle = stringResource(KMR.strings.notify_group_updates_summary),
            ),
        ).toImmutableList(),
    )

    @Composable
    private fun getQuietGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val quiet by remember { EggikuNotify.quietHours() }.collectPrefAsState()
        val formatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
        val hours = remember { (0..23).associateWith { LocalTime.of(it, 0).format(formatter) }.toImmutableMap() }
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.notify_group_quiet),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = EggikuNotify.quietHours(),
                    title = stringResource(KMR.strings.notify_quiet),
                    subtitle = stringResource(KMR.strings.notify_quiet_summary),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = EggikuNotify.quietStart(),
                    entries = hours,
                    title = stringResource(KMR.strings.notify_quiet_from),
                    enabled = quiet,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = EggikuNotify.summaryHour(),
                    entries = hours,
                    title = stringResource(KMR.strings.notify_summary_at),
                    onValueChanged = { hour ->
                        // The morning run moves to the new time
                        EggikuNotify.summaryHour().set(hour)
                        EggikuMorningWorker.setup(context, replace = true)
                        true
                    },
                ),
            ).toImmutableList(),
        )
    }

    @Composable
    private fun getCategoryGroup(): Preference.PreferenceGroup {
        val categories by remember { Injekt.get<GetCategories>().subscribe() }.collectAsState(emptyList())
        val modes by remember { EggikuNotify.categoryModesPref() }.collectPrefAsState()
        val entries = persistentMapOf(
            CategoryMode.ALL.name to stringResource(KMR.strings.notify_mode_all),
            CategoryMode.SUMMARY.name to stringResource(KMR.strings.notify_mode_summary),
            CategoryMode.SILENT.name to stringResource(KMR.strings.notify_mode_silent),
        )
        val defaultName = stringResource(KMR.strings.notify_default_category)
        val items = categories.map { category ->
            Preference.PreferenceItem.BasicListPreference(
                value = modes.firstOrNull { it.substringBefore(':') == category.id.toString() }
                    ?.substringAfter(':')
                    ?: CategoryMode.ALL.name,
                entries = entries,
                title = if (category.isSystemCategory) defaultName else category.name,
                onValueChanged = { name ->
                    EggikuNotify.setMode(category.id, CategoryMode.valueOf(name))
                },
            )
        }
        val note = Preference.PreferenceItem.InfoPreference(stringResource(KMR.strings.notify_category_note))
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.notify_group_category),
            preferenceItems = (listOf(note) + items).toImmutableList(),
        )
    }

    @Composable
    private fun getExtrasGroup(): Preference.PreferenceGroup {
        val recap by remember { EggikuReadingLog.weeklyRecap() }.collectPrefAsState()
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.notify_group_extras),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = EggikuNotify.seriesEnded(),
                    title = stringResource(KMR.strings.notify_extra_ended),
                    subtitle = stringResource(KMR.strings.notify_extra_ended_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = EggikuNotify.closeToTitle(),
                    title = stringResource(KMR.strings.notify_extra_close),
                    subtitle = stringResource(KMR.strings.notify_extra_close_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = EggikuNotify.releaseDay(),
                    title = stringResource(KMR.strings.notify_extra_release),
                    subtitle = stringResource(KMR.strings.notify_extra_release_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = EggikuReadingLog.nightlyReminder(),
                    title = stringResource(KMR.strings.notify_extra_streak),
                    subtitle = stringResource(KMR.strings.notify_extra_streak_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = EggikuReadingLog.weeklyRecap(),
                    title = stringResource(KMR.strings.notify_extra_recap),
                    subtitle = stringResource(KMR.strings.notify_extra_recap_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = EggikuNotify.recapPicture(),
                    title = stringResource(KMR.strings.notify_extra_recap_picture),
                    enabled = recap,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = EggikuNotify.celebrationSound(),
                    entries = persistentMapOf(
                        EggikuNotify.Sound.OFF to stringResource(KMR.strings.notify_sound_off),
                        EggikuNotify.Sound.CHIME to stringResource(KMR.strings.notify_sound_chime),
                        EggikuNotify.Sound.PHONE to stringResource(KMR.strings.notify_sound_phone),
                    ),
                    title = stringResource(KMR.strings.notify_sound),
                ),
            ).toImmutableList(),
        )
    }
}
// KMK <--

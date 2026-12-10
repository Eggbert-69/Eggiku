package eu.kanade.presentation.more.settings.screen

import android.app.Activity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.materialkolor.PaletteStyle
import eu.kanade.core.preference.asState
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.appearance.AppLanguageScreen
import eu.kanade.presentation.more.settings.screen.appearance.EggikuLookScreen
import eu.kanade.presentation.more.settings.screen.appearance.studio.label
import eu.kanade.presentation.more.settings.screen.appearance.studio.openThemeCustomizer
import eu.kanade.presentation.more.settings.screen.appearance.title
import eu.kanade.presentation.theme.EggikuFont
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.EGGIKU_COMIC_WALLPAPER_THEMES
import tachiyomi.presentation.core.components.material.EggikuEffectStrength
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

object SettingsAppearanceScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsAppearanceScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_appearance

    @Composable
    override fun getPreferences(): List<Preference> {
        val uiPreferences = remember { Injekt.get<UiPreferences>() }

        return listOf(
            // KMK -->
            getGuiGroup(),
            // KMK <--
            getThemeGroup(uiPreferences = uiPreferences),
            // KMK -->
            getMangaInfoThemeGroup(uiPreferences = uiPreferences),
            // KMK <--
            getDisplayGroup(uiPreferences = uiPreferences),
            // SY -->
            getNavbarGroup(uiPreferences = uiPreferences),
            getForkGroup(uiPreferences = uiPreferences),
            // SY <--
        )
    }

    // KMK -->
    /** Look: GUI, theme and motion picked on one screen with a preview of your library */
    @Composable
    private fun getGuiGroup(): Preference.PreferenceGroup {
        val navigator = LocalNavigator.currentOrThrow
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val gui by uiPreferences.eggikuGui().collectAsState()
        val appTheme by uiPreferences.appTheme().collectAsState()
        val tablet = isTabletUi()
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.look_title),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(KMR.strings.look_title),
                    subtitle = stringResource(
                        KMR.strings.look_entry_summary,
                        gui.title(),
                        appTheme.titleRes?.let { stringResource(it) } ?: appTheme.name,
                    ),
                    // Unfolded, Settings is two panes: open the Look screen over the whole screen instead of
                    // the right pane, and Back returns to Settings
                    onClick = { (if (tablet) navigator.parent ?: navigator else navigator).push(EggikuLookScreen()) },
                ),
            ),
        )
    }
    // KMK <--

    @Composable
    private fun getThemeGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val themeModePref = uiPreferences.themeMode()
        val themeMode by themeModePref.collectAsState()

        val appThemePref = uiPreferences.appTheme()
        val appTheme by appThemePref.collectAsState()

        val amoledPref = uiPreferences.themeDarkAmoled()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_theme),
            preferenceItems = persistentListOf(
                // KMK -->
                // GUI and theme are picked on the Look screen, at the top of this page
                // KMK <--
                // KMK -->
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(KMR.strings.theme_studio_title),
                    subtitle = stringResource(KMR.strings.theme_studio_entry_summary),
                    // Full screen, even when Settings is split in two
                    onClick = { navigator.openThemeCustomizer() },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.customThemeStyle(),
                    entries = PaletteStyle.entries
                        .associateWith {
                            when (it) {
                                PaletteStyle.TonalSpot ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_tonalspot)
                                PaletteStyle.Neutral ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_neutral)
                                PaletteStyle.Vibrant ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_vibrant)
                                PaletteStyle.Expressive ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_expressive)
                                PaletteStyle.Rainbow ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_rainbow)
                                PaletteStyle.FruitSalad ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_fruitsalad)
                                PaletteStyle.Monochrome ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_monochrome)
                                PaletteStyle.Fidelity ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_fidelity)
                                PaletteStyle.Content ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_content)
                            }
                        }
                        .toImmutableMap(),
                    title = stringResource(KMR.strings.pref_custom_theme_style),
                    enabled = appTheme == AppTheme.CUSTOM,
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                // KMK <--
                // KMK -->
                *scheduleItems(uiPreferences, themeMode).toTypedArray(),
                // KMK <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = amoledPref,
                    title = stringResource(MR.strings.pref_dark_theme_pure_black),
                    enabled = themeMode != ThemeMode.LIGHT,
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                // KMK -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.glassEffect(),
                    title = stringResource(KMR.strings.pref_glass_effect),
                    subtitle = stringResource(KMR.strings.pref_glass_effect_summary),
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.nightTheme(),
                    entries = nightThemeEntries(uiPreferences),
                    title = stringResource(KMR.strings.pref_night_theme),
                    subtitle = stringResource(KMR.strings.pref_night_theme_summary),
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showAllThemes(),
                    title = stringResource(KMR.strings.pref_show_all_themes),
                    subtitle = stringResource(KMR.strings.pref_show_all_themes_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.themeEffects(),
                    title = stringResource(KMR.strings.pref_theme_effects),
                    subtitle = stringResource(KMR.strings.pref_theme_effects_summary),
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                // Comic themes with a painted wallpaper: on or off for the theme you're using
                *listOfNotNull(
                    uiPreferences.effectiveTheme(isSystemInDarkTheme()).name
                        .takeIf { it in EGGIKU_COMIC_WALLPAPER_THEMES }
                        ?.let { theme ->
                            Preference.PreferenceItem.SwitchPreference(
                                preference = uiPreferences.comicWallpaper(theme),
                                title = stringResource(KMR.strings.pref_comic_wallpaper),
                                subtitle = stringResource(KMR.strings.pref_comic_wallpaper_summary),
                                onValueChanged = {
                                    (context as? Activity)?.let { ActivityCompat.recreate(it) }
                                    true
                                },
                            )
                        },
                ).toTypedArray(),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.effectStrength(),
                    entries = EggikuEffectStrength.entries
                        .associateWith { stringResource(it.label()) }
                        .toImmutableMap(),
                    title = stringResource(KMR.strings.pref_effect_strength),
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.eggikuSmoothScrolling(),
                    title = stringResource(KMR.strings.pref_smooth_scrolling),
                    subtitle = stringResource(KMR.strings.pref_smooth_scrolling_summary),
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.themePacks(),
                    title = stringResource(KMR.strings.pref_theme_packs),
                    subtitle = stringResource(KMR.strings.pref_theme_packs_summary),
                ),
                // KMK <--
            ),
        )
    }

    // KMK -->
    @Composable
    private fun getMangaInfoThemeGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val scope = rememberCoroutineScope()
        val mangaInfoThemeCoverBased by remember {
            Injekt.get<UiPreferences>().themeCoverBased().asState(scope)
        }
        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.pref_manga_info),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.themeCoverBased(),
                    title = stringResource(KMR.strings.pref_theme_cover_based),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.themeCoverBasedStyle(),
                    entries = PaletteStyle.entries
                        .associateWith {
                            when (it) {
                                PaletteStyle.TonalSpot ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_tonalspot)
                                PaletteStyle.Neutral ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_neutral)
                                PaletteStyle.Vibrant ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_vibrant)
                                PaletteStyle.Expressive ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_expressive)
                                PaletteStyle.Rainbow ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_rainbow)
                                PaletteStyle.FruitSalad ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_fruitsalad)
                                PaletteStyle.Monochrome ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_monochrome)
                                PaletteStyle.Fidelity ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_fidelity)
                                PaletteStyle.Content ->
                                    stringResource(KMR.strings.pref_theme_cover_based_style_content)
                            }
                        }
                        .toImmutableMap(),
                    title = stringResource(KMR.strings.pref_theme_cover_based_style),
                    enabled = mangaInfoThemeCoverBased,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.usePanoramaCoverMangaInfo(),
                    title = stringResource(KMR.strings.pref_panorama_cover),
                    subtitle = stringResource(KMR.strings.pref_panorama_cover_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.topAlignCover(),
                    title = stringResource(KMR.strings.pref_top_align_cover),
                    subtitle = stringResource(KMR.strings.pref_top_align_cover_summary),
                ),
            ),
        )
    }
    // KMK <--

    @Composable
    private fun getDisplayGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val now = remember { LocalDate.now() }

        val dateFormat by uiPreferences.dateFormat().collectAsState()
        val formattedNow = remember(dateFormat) {
            UiPreferences.dateFormat(dateFormat).format(now)
        }

        val currentLanguage = remember {
            AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag() ?: ""
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_display),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_app_language) +
                        if (currentLanguage.isNotEmpty() && !currentLanguage.startsWith("en")) " (App Language)" else "",
                    onClick = { navigator.push(AppLanguageScreen()) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.tabletUiMode(),
                    entries = TabletUiMode.entries
                        .associateWith { stringResource(it.titleRes) }
                        .toImmutableMap(),
                    title = stringResource(MR.strings.pref_tablet_ui_mode),
                    onValueChanged = {
                        context.toast(MR.strings.requires_app_restart)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.dateFormat(),
                    entries = DateFormats
                        .associateWith {
                            val formattedDate = UiPreferences.dateFormat(it).format(now)
                            "${it.ifEmpty { stringResource(MR.strings.label_default) }} ($formattedDate)"
                        }
                        .toImmutableMap(),
                    title = stringResource(MR.strings.pref_date_format),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.relativeTime(),
                    title = stringResource(MR.strings.pref_relative_format),
                    subtitle = stringResource(
                        MR.strings.pref_relative_format_summary,
                        stringResource(MR.strings.relative_time_today),
                        formattedNow,
                    ),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.imagesInDescription(),
                    title = stringResource(MR.strings.pref_display_images_description),
                ),
            ),
        )
    }

    // SY -->
    @Composable
    fun getForkGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        val previewsRowCount by uiPreferences.previewsRowCount().collectAsState()
        // KMK -->
        val context = LocalContext.current
        // KMK <--

        return Preference.PreferenceGroup(
            stringResource(SYMR.strings.pref_category_fork),
            preferenceItems = persistentListOf(
                // KMK -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.usePanoramaCoverFlow(),
                    title = stringResource(KMR.strings.pref_panorama_cover_flow),
                    subtitle = stringResource(KMR.strings.pref_panorama_cover_flow_summary),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.eggikuFont(),
                    entries = EggikuFont.entries
                        .associateWith { stringResource(it.title) }
                        .toImmutableMap(),
                    title = stringResource(KMR.strings.font_title),
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(KMR.strings.icon_title),
                ) {
                    EggikuIconPicker()
                },
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.eggikuIntroAnimation(),
                    title = stringResource(KMR.strings.eggiku_pref_intro_animation),
                    subtitle = stringResource(KMR.strings.eggiku_pref_intro_animation_summary),
                ),
                // KMK <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.expandFilters(),
                    title = stringResource(SYMR.strings.toggle_expand_search_filters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.recommendsInOverflow(),
                    title = stringResource(SYMR.strings.put_recommends_in_overflow),
                    subtitle = stringResource(SYMR.strings.put_recommends_in_overflow_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.mergeInOverflow(),
                    title = stringResource(SYMR.strings.put_merge_in_overflow),
                    subtitle = stringResource(SYMR.strings.put_merge_in_overflow_summary),
                ),
                Preference.PreferenceItem.SliderPreference(
                    value = previewsRowCount,
                    valueRange = 0..10,
                    title = stringResource(SYMR.strings.pref_previews_row_count),
                    valueString = if (previewsRowCount > 0) {
                        pluralStringResource(
                            SYMR.plurals.row_count,
                            previewsRowCount,
                            previewsRowCount,
                        )
                    } else {
                        stringResource(MR.strings.disabled)
                    },
                    onValueChanged = { uiPreferences.previewsRowCount().set(it) },
                ),
            ),
        )
    }

    @Composable
    fun getNavbarGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            stringResource(SYMR.strings.pref_category_navbar),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showNavUpdates(),
                    title = stringResource(SYMR.strings.pref_hide_updates_button),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showNavHistory(),
                    title = stringResource(SYMR.strings.pref_hide_history_button),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.bottomBarLabels(),
                    title = stringResource(SYMR.strings.pref_show_bottom_bar_labels),
                ),
            ),
        )
    }
    // SY <--

    // KMK -->
    @Composable
    private fun nightThemeEntries(uiPreferences: UiPreferences): ImmutableMap<String, String> {
        val same = stringResource(KMR.strings.pref_night_theme_same)
        val names = AppTheme.entries
            .filter { it.titleRes != null && it != AppTheme.MONET && uiPreferences.isThemeAvailable(it) }
            .map { it.name to stringResource(it.titleRes!!) }
        return (listOf("" to same) + names).toMap().toImmutableMap()
    }

    @Composable
    private fun scheduleItems(
        uiPreferences: UiPreferences,
        themeMode: ThemeMode,
    ): List<Preference.PreferenceItem<out Any, out Any>> {
        if (themeMode != ThemeMode.SCHEDULED) return emptyList()
        val hours = (0..23).associateWith { hour ->
            LocalTime.of(hour, 0).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
        }.toImmutableMap()
        return listOf(
            Preference.PreferenceItem.ListPreference(
                preference = uiPreferences.darkScheduleStartHour(),
                entries = hours,
                title = stringResource(KMR.strings.pref_dark_schedule_start),
                onValueChanged = {
                    setAppCompatDelegateThemeMode(ThemeMode.SCHEDULED)
                    true
                },
            ),
            Preference.PreferenceItem.ListPreference(
                preference = uiPreferences.darkScheduleEndHour(),
                entries = hours,
                title = stringResource(KMR.strings.pref_dark_schedule_end),
                onValueChanged = {
                    setAppCompatDelegateThemeMode(ThemeMode.SCHEDULED)
                    true
                },
            ),
        )
    }
    // KMK <--
}

private val DateFormats = listOf(
    "", // Default
    "MM/dd/yy",
    "dd/MM/yy",
    "yyyy-MM-dd",
    "dd MMM yyyy",
    "MMM dd, yyyy",
)

// KMK -->
internal fun themeModeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.LIGHT -> MR.strings.theme_light
    ThemeMode.DARK -> MR.strings.theme_dark
    ThemeMode.SYSTEM -> MR.strings.theme_system
    ThemeMode.SCHEDULED -> KMR.strings.theme_scheduled
}
// KMK <--

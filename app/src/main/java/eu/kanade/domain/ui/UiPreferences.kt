package eu.kanade.domain.ui

import androidx.compose.material3.FabPosition
import com.materialkolor.PaletteStyle
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.EarnedAppThemes
import eu.kanade.domain.ui.model.EggikuRetiredThemes
import eu.kanade.domain.ui.model.HiddenAppThemes
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.exclusiveGui
import eu.kanade.presentation.theme.EggikuFont
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.presentation.core.components.material.DEFAULT_GLASS_GRAIN
import tachiyomi.presentation.core.components.material.EggikuBackgroundStyle
import tachiyomi.presentation.core.components.material.EggikuCorners
import tachiyomi.presentation.core.components.material.EggikuEffectColors
import tachiyomi.presentation.core.components.material.EggikuEffectStrength
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.EggikuGuiMix
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuMotionLevel
import tachiyomi.presentation.core.components.material.EggikuMotionLook
import tachiyomi.presentation.core.components.material.EggikuTextureKind
import tachiyomi.presentation.core.components.material.EggikuTopBarStyle
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class UiPreferences(
    private val preferenceStore: PreferenceStore,
) {

    fun themeMode() = preferenceStore.getEnum("pref_theme_mode_key", ThemeMode.SYSTEM)

    fun appTheme() = preferenceStore.getEnum(
        "pref_app_theme",
        AppTheme.MONET,
    )

    fun themeDarkAmoled() = preferenceStore.getBoolean("pref_theme_dark_amoled_key", false)

    // KMK -->
    fun colorTheme() = preferenceStore.getInt("pref_color_theme", 0xFFDF0090.toInt())

    fun customThemeStyle() = preferenceStore.getEnum("pref_custom_theme_style_key", PaletteStyle.Fidelity)

    fun themeCoverBased() = preferenceStore.getBoolean("pref_theme_cover_based_key", true)

    fun themeCoverBasedStyle() = preferenceStore.getEnum("pref_theme_cover_based_style_key", PaletteStyle.Vibrant)

    fun preloadLibraryColor() = preferenceStore.getBoolean("pref_preload_library_color_key", true)

    fun glassEffect() = preferenceStore.getBoolean("pref_glass_effect_key", true)

    // KMK -->
    /** Whether the hidden Glib Glorb theme shows in the theme list */
    fun glibGlorbUnlocked() = preferenceStore.getBoolean("eggiku_glib_glorb_unlocked", false)

    /** Names of the other hidden themes that have been found */
    fun unlockedHiddenThemes() = preferenceStore.getStringSet("eggiku_unlocked_hidden_themes", emptySet())

    fun isHiddenThemeUnlocked(theme: AppTheme): Boolean = when (theme) {
        AppTheme.GLIB_GLORB -> glibGlorbUnlocked().get()
        else -> theme.name in unlockedHiddenThemes().get()
    }

    /** Shows the themes you'd otherwise earn by reading (not the secret ones) */
    fun showAllThemes() = preferenceStore.getBoolean("eggiku_show_all_themes", false)

    /** Whether a hidden theme can be picked: found, earned, or shown by "Show all themes" */
    fun isThemeAvailable(theme: AppTheme): Boolean {
        // A style exclusive is only offered while its GUI is on (the Library's GUI, with Mix on)
        theme.exclusiveGui?.let { return it == (eggikuGuiMix()?.library ?: eggikuGui().get()) }
        return theme !in HiddenAppThemes || isHiddenThemeUnlocked(theme) ||
            (theme in EarnedAppThemes && showAllThemes().get())
    }

    /** Theme used while dark mode is on; empty means the same theme day and night */
    fun nightTheme() = preferenceStore.getString("eggiku_night_theme", "")

    fun nightThemeOverride(): AppTheme? {
        val name = nightTheme().get()
        return AppTheme.entries.firstOrNull { it.name == name && it.titleRes != null && isThemeAvailable(it) }
    }

    /** The theme to show right now: the night theme while dark mode is on, if one is set */
    fun effectiveTheme(isDark: Boolean): AppTheme {
        val theme = (if (isDark) nightThemeOverride() else null) ?: appTheme().get()
        // A style exclusive left over from another GUI falls back to the default
        return if (theme.exclusiveGui != null && !isThemeAvailable(theme)) AppTheme.DEFAULT else theme
    }

    /** Ask for the screen's highest refresh rate everywhere in Eggiku */
    fun eggikuSmoothScrolling() = preferenceStore.getBoolean("eggiku_smooth_scrolling", true)

    /** The little touches some themes have (rain, koi, fizz, beams…) */
    fun themeEffects() = preferenceStore.getBoolean("eggiku_theme_effects", true)

    /** The painted wallpaper under a comic theme's effect, on or off for each theme on its own */
    fun comicWallpaper(theme: String) =
        preferenceStore.getBoolean("eggiku_comic_wallpaper_${theme.lowercase()}", true)

    /** How strong theme effects are: Subtle, Normal or Bold */
    fun effectStrength() = preferenceStore.getEnum("eggiku_effect_strength", EggikuEffectStrength.NORMAL)

    /** Picking a theme also switches to its matching app icon, avatar backdrop and reader background */
    fun themePacks() = preferenceStore.getBoolean("eggiku_theme_packs", true)

    /** Week ("2026-W48") whose theme suggestion you closed on the More tab */
    fun themeOfWeekDismissed() = preferenceStore.getString("eggiku_theme_week_dismissed", "")

    // App font (bundled open fonts, or the phone's own)
    fun eggikuFont() = preferenceStore.getEnum("eggiku_font", EggikuFont.SYSTEM)

    // Plays the egg-cracking intro all the way through when the app opens
    fun eggikuIntroAnimation() = preferenceStore.getBoolean("eggiku_intro_animation", true)

    /** Set right before the rocket's smoke hands over to the new theme, so the smoke can clear on it */
    fun glibGlorbRevealPending() = preferenceStore.getBoolean(
        Preference.appStateKey("eggiku_glib_glorb_reveal"),
        false,
    )
    // KMK <--

    fun showAdvancedSettings() = preferenceStore.getBoolean("eggiku_show_advanced_settings", false)

    fun darkScheduleStartHour() = preferenceStore.getInt("eggiku_dark_schedule_start", 19)

    fun darkScheduleEndHour() = preferenceStore.getInt("eggiku_dark_schedule_end", 7)

    fun customThemeBackground() = preferenceStore.getInt("eggiku_custom_theme_background", 0)

    fun customThemeAccent() = preferenceStore.getInt("eggiku_custom_theme_accent", 0)

    fun customThemeText() = preferenceStore.getInt("eggiku_custom_theme_text", 0)

    fun customThemeCards() = preferenceStore.getInt("eggiku_custom_theme_cards", 0)

    fun customThemeAccent2() = preferenceStore.getInt("eggiku_custom_theme_accent2", 0)

    /** Light-mode colors of the Custom theme; never set means the same colors as dark mode */
    fun customThemeLight() = preferenceStore.getString("eggiku_custom_theme_light", "")

    /** Effect the Custom theme uses (an effect's name), empty for none */
    fun customThemeEffect() = preferenceStore.getString("eggiku_custom_theme_effect", "")

    /** Your saved custom themes */
    fun customThemes() = preferenceStore.getString("eggiku_custom_themes", "")

    /** Saved custom theme you're using right now */
    fun customThemeActiveId() = preferenceStore.getString("eggiku_custom_theme_active", "")

    /** How round cards, bars and sheets are */
    fun eggikuCorners() = preferenceStore.getEnum("eggiku_corners", EggikuCorners.BUBBLY)

    /** 0..100: how see-through glass surfaces are */
    fun glassStrength() = preferenceStore.getInt("eggiku_glass_strength", 50)

    /** Flat tab bar along the edge instead of the floating capsule */
    fun flatTabBar() = preferenceStore.getBoolean("eggiku_flat_tab_bar", false)

    /** Less space between list cards */
    fun compactLists() = preferenceStore.getBoolean("eggiku_compact_lists", false)

    /** What's behind every screen: plain, moving colors, or a picture */
    fun backgroundStyle() = preferenceStore.getEnum("eggiku_background_style", EggikuBackgroundStyle.PLAIN)

    /** The background picture's file, in the app's own storage */
    fun backgroundImage() = preferenceStore.getString("eggiku_background_image", "")

    /** 0..100 */
    fun backgroundBlur() = preferenceStore.getInt("eggiku_background_blur", 40)

    /** 0..100: how much the theme's color covers the picture */
    fun backgroundDim() = preferenceStore.getInt("eggiku_background_dim", 55)

    /** Text size, in percent */
    fun textScale() = preferenceStore.getInt("eggiku_text_scale", 100)

    /** 0..100: how much the accent tints glass */
    fun glassTint() = preferenceStore.getInt("eggiku_glass_tint", 0)

    /** 0..30: grain in frosted glass, in percent */
    fun glassGrain() = preferenceStore.getInt("eggiku_glass_grain", (DEFAULT_GLASS_GRAIN * 100).toInt())

    /** Texture behind matte themes */
    fun matteTexture() = preferenceStore.getEnum("eggiku_matte_texture", EggikuTextureKind.FINE_GRAIN)

    /** 0..100: how strong the matte texture is */
    fun matteTextureStrength() = preferenceStore.getInt("eggiku_matte_texture_strength", 50)

    /** Every animation choice from the theme customizer's Motion tab, encoded by EggikuMotion */
    fun eggikuMotion() = preferenceStore.getString("eggiku_motion", "")

    /** How the bar at the top of screens looks */
    fun topBarStyle() = preferenceStore.getEnum("eggiku_top_bar", EggikuTopBarStyle.FROSTED)

    /** Which colors theme effects use */
    fun effectColors() = preferenceStore.getEnum("eggiku_effect_colors", EggikuEffectColors.THEME)

    /** Themes you've hearted, by name */
    fun favoriteThemes() = preferenceStore.getStringSet("eggiku_favorite_themes", emptySet())

    /** Look screen: the themes you used last, newest first, as names joined by commas */
    fun recentThemes() = preferenceStore.getString(Preference.appStateKey("eggiku_recent_themes"), "")

    /** Remembers [theme] as the newest of the last few themes used */
    fun rememberRecentTheme(theme: AppTheme) {
        val list = listOf(theme.name) + recentThemes().get().split(',').filter { it.isNotBlank() && it != theme.name }
        recentThemes().set(list.take(RECENT_THEMES).joinToString(","))
    }

    /** Look screen > Motion: Full, Calm or Off */
    fun eggikuMotionLevel() = preferenceStore.getEnum("eggiku_motion_level", EggikuMotionLevel.FULL)

    /** The Look screen has been opened once after the update that brought it (or after onboarding) */
    fun eggikuLookShown() = preferenceStore.getBoolean(Preference.appStateKey("eggiku_look_shown"), false)

    /** Everyone moved once onto the shared snappy spring with the settle jiggle */
    fun eggikuSnappyMotionMoved() = preferenceStore.getBoolean(Preference.appStateKey("eggiku_snappy_motion_moved"), false)

    /**
     * Moves everyone once onto the shared snappy spring with the settle jiggle (the Snappy look),
     * keeping their on/off extras (haptics, Eggling idle, theme reveal, celebrations)
     */
    fun moveToSnappyMotionOnce() {
        if (eggikuSnappyMotionMoved().get()) return
        val current = EggikuMotion.decode(eggikuMotion().get())
        eggikuMotion().set(current.withLook(EggikuMotionLook.SNAPPY).encode())
        eggikuSnappyMotionMoved().set(true)
    }

    // KMK -->
    /** Moves anyone on a retired theme (and their favorites, recents and night theme) to its closest match */
    fun moveOffRetiredThemes() {
        val raw = preferenceStore.getString("pref_app_theme", "")
        raw.get().takeIf { it in EggikuRetiredThemes.replacements }?.let { raw.set(EggikuRetiredThemes.replace(it)) }
        nightTheme().get().takeIf { it in EggikuRetiredThemes.replacements }?.let {
            nightTheme().set(EggikuRetiredThemes.replace(it))
        }
        val favorites = favoriteThemes().get()
        if (favorites.any { it in EggikuRetiredThemes.replacements }) {
            favoriteThemes().set(favorites.map(EggikuRetiredThemes::replace).toSet())
        }
        val recents = recentThemes().get().split(',').filter { it.isNotBlank() }
        if (recents.any { it in EggikuRetiredThemes.replacements }) {
            recentThemes().set(recents.map(EggikuRetiredThemes::replace).distinct().joinToString(","))
        }
    }
    // KMK <--

    /** Switch to a different favorite theme each day */
    fun shuffleFavorites() = preferenceStore.getBoolean("eggiku_shuffle_favorites", false)

    /** The reader background was put back to black after theme packs stopped changing it */
    fun readerBlackFixed() = preferenceStore.getBoolean(Preference.appStateKey("eggiku_reader_black_fixed"), false)

    /** The day (epoch day) the favorites were last shuffled */
    fun shuffleDay() = preferenceStore.getLong(Preference.appStateKey("eggiku_shuffle_day"), 0L)

    /** The GUI picked in Settings > Appearance > GUI; Classic (CUSTOM) follows the theme customizer */
    fun eggikuGui() = preferenceStore.getEnum(
        "eggiku_gui_v2",
        // A pick from the first GUI update carries over
        EggikuGui.fromLegacy(preferenceStore.getString("eggiku_gui", "").get()),
    )

    /** Look > Mix: a different GUI for Library, Browse, History, title pages and the reader */
    fun eggikuGuiMixOn() = preferenceStore.getBoolean("eggiku_gui_mix_on", false)

    /** Look > Mix picks, saved as PART:GUI pairs */
    fun eggikuGuiMixRaw() = preferenceStore.getString("eggiku_gui_mix", "")

    /** The mix in use, or null when Mix is off */
    fun eggikuGuiMix(): EggikuGuiMix? =
        if (eggikuGuiMixOn().get()) EggikuGuiMix.decode(eggikuGuiMixRaw().get(), eggikuGui().get()) else null

    /** The "pick your new look" prompt was shown (or onboarding already asked) */
    fun eggikuGuiAsked() = preferenceStore.getBoolean(Preference.appStateKey("eggiku_gui_asked"), false)

    /** Midnight Ink was removed: anyone still on it goes to Classic and gets asked to pick again */
    fun retireMidnightInk() {
        val raw = preferenceStore.getString("eggiku_gui_v2", "")
        if (raw.get() == "MIDNIGHT_INK") {
            raw.set(EggikuGui.CUSTOM.name)
            eggikuGuiAsked().set(false)
        }
    }
    // KMK <--

    fun relativeTime() = preferenceStore.getBoolean("relative_time_v2", true)

    fun dateFormat() = preferenceStore.getString("app_date_format", "")

    fun tabletUiMode() = preferenceStore.getEnum("tablet_ui_mode", TabletUiMode.AUTOMATIC)

    fun imagesInDescription() = preferenceStore.getBoolean("pref_render_images_description", true)

    // SY -->

    fun expandFilters() = preferenceStore.getBoolean("eh_expand_filters", false)

    fun hideFeedTab() = preferenceStore.getBoolean("hide_latest_tab", false)

    fun feedTabInFront() = preferenceStore.getBoolean("latest_tab_position", false)

    // KMK -->
    fun expandRelatedMangas() = preferenceStore.getBoolean("expand_related_mangas", true)

    fun relatedMangasInOverflow() = preferenceStore.getBoolean("related_mangas_in_overflow", false)

    fun showHomeOnRelatedMangas() = preferenceStore.getBoolean("show_home_on_related_mangas", true)

    fun readButtonPosition() = preferenceStore.getString("reading_button_position", FabPosition.End.toString())

    fun usePanoramaCoverFlow() = preferenceStore.getBoolean("use_panorama_cover_flow", false)

    fun usePanoramaCoverAlways() = preferenceStore.getBoolean("use_panorama_cover_grid", true)

    fun usePanoramaCoverMangaInfo() = preferenceStore.getBoolean("use_panorama_cover_manga_info", false)

    fun topAlignCover() = preferenceStore.getBoolean("top_align_cover", false)
    // KMK <--

    fun recommendsInOverflow() = preferenceStore.getBoolean("recommends_in_overflow", false)

    fun mergeInOverflow() = preferenceStore.getBoolean("merge_in_overflow", true)

    fun previewsRowCount() = preferenceStore.getInt("pref_previews_row_count", 4)

    fun useNewSourceNavigation() = preferenceStore.getBoolean("use_new_source_navigation", true)

    fun bottomBarLabels() = preferenceStore.getBoolean("pref_show_bottom_bar_labels", true)

    fun showNavUpdates() = preferenceStore.getBoolean("pref_show_updates_button", true)

    fun showNavHistory() = preferenceStore.getBoolean("pref_show_history_button", true)

    // SY <--

    companion object {
        private const val RECENT_THEMES = 6

        fun dateFormat(format: String): DateTimeFormatter = when (format) {
            "" -> DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
            else -> DateTimeFormatter.ofPattern(format, Locale.getDefault())
        }
    }
}

package mihon.feature.tutorial

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.screen.appearance.EggikuThemePickerScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.delay
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR

// KMK -->
/** Eggiku: what the tutorial walks through, section by section */
object EggikuTutorialSections {

    /** Back to the main tabs and onto [tab] */
    private suspend fun home(navigator: Navigator, tab: HomeScreen.Tab) {
        if (navigator.size > 1) navigator.popUntilRoot()
        HomeScreen.openTab(tab)
    }

    /** One of the pages at the top of Browse */
    private suspend fun browsePage(navigator: Navigator, page: StringResource) {
        home(navigator, HomeScreen.Tab.Browse())
        // Give Browse a moment to come up before flipping its page
        delay(BROWSE_SETTLE_MS)
        BrowseTab.showPage(page)
    }

    private fun push(navigator: Navigator, screen: Screen) {
        if (navigator.lastItem::class != screen::class) navigator.push(screen)
    }

    private const val BROWSE_SETTLE_MS = 120L

    val basics = EggikuTutorialSection(
        id = "basics",
        title = KMR.strings.tut_section_basics,
        summary = KMR.strings.tut_section_basics_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_basics_welcome_title,
                body = KMR.strings.tut_basics_welcome_body,
                go = { home(it, HomeScreen.Tab.Library()) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_basics_library_title,
                body = KMR.strings.tut_basics_library_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(LibraryTab))),
                go = { home(it, HomeScreen.Tab.Library()) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_basics_updates_title,
                body = KMR.strings.tut_basics_updates_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(UpdatesTab))),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_basics_history_title,
                body = KMR.strings.tut_basics_history_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(HistoryTab))),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_basics_browse_title,
                body = KMR.strings.tut_basics_browse_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(BrowseTab))),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_basics_more_title,
                body = KMR.strings.tut_basics_more_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(MoreTab))),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_basics_slide_title,
                body = KMR.strings.tut_basics_slide_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(BrowseTab)), EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(LibraryTab))),
            ),
        ),
    )

    val library = EggikuTutorialSection(
        id = "library",
        title = KMR.strings.tut_section_library,
        summary = KMR.strings.tut_section_library_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_library_pills_title,
                body = KMR.strings.tut_library_pills_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.LIBRARY_PILLS)),
                go = { home(it, HomeScreen.Tab.Library()) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_library_search_title,
                body = KMR.strings.tut_library_search_body,
                targets = listOf(EggikuTutorialTarget.Action(MR.strings.action_search)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_library_filter_title,
                body = KMR.strings.tut_library_filter_body,
                targets = listOf(EggikuTutorialTarget.Action(MR.strings.action_filter)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_library_view_title,
                body = KMR.strings.tut_library_view_body,
                targets = listOf(EggikuTutorialTarget.Action(KMR.strings.action_show_as_grid), EggikuTutorialTarget.Action(KMR.strings.action_show_as_list)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_library_tools_title,
                body = KMR.strings.tut_library_tools_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.LIBRARY_TOOLS)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_library_select_title,
                body = KMR.strings.tut_library_select_body,
            ),
        ),
    )

    val browse = EggikuTutorialSection(
        id = "browse",
        title = KMR.strings.tut_section_browse,
        summary = KMR.strings.tut_section_browse_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_browse_sources_title,
                body = KMR.strings.tut_browse_sources_body,
                targets = listOf(EggikuTutorialTarget.Page(MR.strings.label_sources)),
                go = { browsePage(it, MR.strings.label_sources) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_browse_global_title,
                body = KMR.strings.tut_browse_global_body,
                targets = listOf(EggikuTutorialTarget.Action(MR.strings.action_global_search)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_browse_egg_title,
                body = KMR.strings.tut_browse_egg_body,
                targets = listOf(EggikuTutorialTarget.Action(KMR.strings.action_show_nsfw_sources), EggikuTutorialTarget.Action(KMR.strings.action_hide_nsfw_sources)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_browse_extensions_title,
                body = KMR.strings.tut_browse_extensions_body,
                targets = listOf(EggikuTutorialTarget.Page(MR.strings.label_extensions)),
                go = { browsePage(it, MR.strings.label_extensions) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_browse_repos_title,
                body = KMR.strings.tut_browse_repos_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.OVERFLOW)),
            ),
        ),
    )

    val reading = EggikuTutorialSection(
        id = "reading",
        title = KMR.strings.tut_section_reading,
        summary = KMR.strings.tut_section_reading_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_reading_open_title,
                body = KMR.strings.tut_reading_open_body,
                go = { home(it, HomeScreen.Tab.History) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_reading_menu_title,
                body = KMR.strings.tut_reading_menu_body,
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_reading_fold_title,
                body = KMR.strings.tut_reading_fold_body,
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_reading_translate_title,
                body = KMR.strings.tut_reading_translate_body,
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_reading_music_title,
                body = KMR.strings.tut_reading_music_body,
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_reading_time_title,
                body = KMR.strings.tut_reading_time_body,
            ),
        ),
    )

    val updates = EggikuTutorialSection(
        id = "updates",
        title = KMR.strings.tut_section_updates,
        summary = KMR.strings.tut_section_updates_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_updates_refresh_title,
                body = KMR.strings.tut_updates_refresh_body,
                targets = listOf(EggikuTutorialTarget.Action(MR.strings.action_update_library)),
                go = { home(it, HomeScreen.Tab.Updates) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_updates_upcoming_title,
                body = KMR.strings.tut_updates_upcoming_body,
                targets = listOf(EggikuTutorialTarget.Action(MR.strings.action_view_upcoming)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_updates_history_title,
                body = KMR.strings.tut_updates_history_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.tabTarget(HistoryTab))),
                go = { home(it, HomeScreen.Tab.History) },
            ),
        ),
    )

    val migrate = EggikuTutorialSection(
        id = "migrate",
        title = KMR.strings.tut_section_migrate,
        summary = KMR.strings.tut_section_migrate_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_migrate_tab_title,
                body = KMR.strings.tut_migrate_tab_body,
                targets = listOf(EggikuTutorialTarget.Page(MR.strings.label_migration)),
                go = { browsePage(it, MR.strings.label_migration) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_migrate_many_title,
                body = KMR.strings.tut_migrate_many_body,
                targets = listOf(EggikuTutorialTarget.Page(MR.strings.label_migration)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_migrate_background_title,
                body = KMR.strings.tut_migrate_background_body,
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_migrate_errors_title,
                body = KMR.strings.tut_migrate_errors_body,
                targets = listOf(EggikuTutorialTarget.More(KMR.strings.more_errors)),
                go = { home(it, HomeScreen.Tab.More(toDownloads = false)) },
            ),
        ),
    )

    val more = EggikuTutorialSection(
        id = "more",
        title = KMR.strings.tut_section_more,
        summary = KMR.strings.tut_section_more_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_more_hero_title,
                body = KMR.strings.tut_more_hero_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.MORE_HERO)),
                go = { home(it, HomeScreen.Tab.More(toDownloads = false)) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_more_stats_title,
                body = KMR.strings.tut_more_stats_body,
                targets = listOf(EggikuTutorialTarget.Id(EggikuTutorial.MORE_STATS)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_more_achievements_title,
                body = KMR.strings.tut_more_achievements_body,
                targets = listOf(EggikuTutorialTarget.More(KMR.strings.ach_title)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_more_categories_title,
                body = KMR.strings.tut_more_categories_body,
                targets = listOf(EggikuTutorialTarget.More(MR.strings.categories)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_more_backup_title,
                body = KMR.strings.tut_more_backup_body,
                targets = listOf(EggikuTutorialTarget.More(KMR.strings.more_backup)),
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_more_eggikuupdates_title,
                body = KMR.strings.tut_more_eggikuupdates_body,
                targets = listOf(EggikuTutorialTarget.More(KMR.strings.eggiku_updates)),
            ),
        ),
    )

    val settings = EggikuTutorialSection(
        id = "settings",
        title = KMR.strings.tut_section_settings,
        summary = KMR.strings.tut_section_settings_summary,
        steps = listOf(
            EggikuTutorialStep(
                title = KMR.strings.tut_settings_settings_title,
                body = KMR.strings.tut_settings_settings_body,
                targets = listOf(EggikuTutorialTarget.More(MR.strings.label_settings)),
                go = { home(it, HomeScreen.Tab.More(toDownloads = false)) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_settings_appearance_title,
                body = KMR.strings.tut_settings_appearance_body,
                targets = listOf(EggikuTutorialTarget.Pref(MR.strings.pref_category_appearance)),
                go = { push(it, SettingsScreen()) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_settings_themes_title,
                body = KMR.strings.tut_settings_themes_body,
                go = { push(it, EggikuThemePickerScreen()) },
            ),
            EggikuTutorialStep(
                title = KMR.strings.tut_settings_done_title,
                body = KMR.strings.tut_settings_done_body,
            ),
        ),
    )
    val all: List<EggikuTutorialSection> = listOf(basics, library, browse, reading, updates, migrate, more, settings)

    fun byId(id: String): EggikuTutorialSection? = all.firstOrNull { it.id == id }
}
// KMK <--

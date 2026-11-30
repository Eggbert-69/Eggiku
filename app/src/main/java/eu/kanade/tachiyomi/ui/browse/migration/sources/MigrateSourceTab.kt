package eu.kanade.tachiyomi.ui.browse.migration.sources

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.MigrateSourceScreen
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import mihon.feature.migration.config.MigrationConfigScreen
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.EggikuTutorialSections
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun Screen.migrateSourceTab(): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val screenModel = rememberScreenModel { MigrateSourceScreenModel() }
    val state by screenModel.state.collectAsState()
    // KMK -->
    val scope = rememberCoroutineScope()
    // KMK <--

    return TabContent(
        titleRes = MR.strings.label_migration,
        actions = persistentListOf(
            // KMK -->
            // Walks through migrating on this screen instead of opening Komikku's guide
            AppBar.Action(
                title = stringResource(KMR.strings.tutorial_title),
                icon = Icons.Outlined.School,
                onClick = { EggikuTutorial.start(EggikuTutorialSections.migrate) },
            ),
            // KMK <--
        ),
        content = { contentPadding, _ ->
            MigrateSourceScreen(
                state = state,
                contentPadding = contentPadding,
                onClickItem = { source ->
                    navigator.push(MigrateMangaScreen(source.id))
                },
                onToggleSortingDirection = screenModel::toggleSortingDirection,
                onToggleSortingMode = screenModel::toggleSortingMode,
                // KMK -->
                onChangeSearchQuery = screenModel::search,
                onToggleSelection = { source -> screenModel.toggleSelection(source.id) },
                onSelectOldOrMissing = screenModel::selectOldOrMissing,
                onSelectAll = screenModel::selectAll,
                onClearSelection = screenModel::clearSelection,
                onMigrateSelected = {
                    scope.launch {
                        val ids = screenModel.selectedMangaIds()
                        if (ids.isNotEmpty()) {
                            screenModel.clearSelection()
                            // One setup for everything picked; "Migrate in background" is on that screen
                            navigator.push(MigrationConfigScreen(ids))
                        }
                    }
                },
                // KMK <--
            )
        },
    )
}

package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.components.EggikuTabIcons
import eu.kanade.presentation.library.DeleteLibraryMangaDialog
import eu.kanade.presentation.library.LibrarySettingsDialog
import eu.kanade.presentation.library.components.EggikuBulkEdit
import eu.kanade.presentation.library.components.EggikuBulkEditDialog
import eu.kanade.presentation.library.components.EggikuOfflineShelf
import eu.kanade.presentation.library.components.EggikuSelectByRuleDialog
import eu.kanade.presentation.library.components.LibraryContent
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.components.SyncFavoritesConfirmDialog
import eu.kanade.presentation.library.components.SyncFavoritesProgressDialog
import eu.kanade.presentation.library.components.SyncFavoritesWarningDialog
import eu.kanade.presentation.manga.components.LibraryBottomActionMenu
import eu.kanade.presentation.util.Tab
import eu.kanade.presentation.watch.EggflixLibraryButton
import eu.kanade.presentation.watch.EggflixScreen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService
import eu.kanade.tachiyomi.data.connections.discord.DiscordScreen
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.data.offline.EggikuOffline
import eu.kanade.tachiyomi.data.smart.EggikuSmart
import eu.kanade.tachiyomi.data.stats.EggikuWidgetBridge
import eu.kanade.tachiyomi.data.sync.SyncDataJob
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.ui.browse.source.SourcesScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.util.system.toast
import exh.favorites.FavoritesSyncStatus
import exh.recs.RecommendsScreen
import exh.recs.batch.RecommendationSearchBottomSheetDialog
import exh.recs.batch.RecommendationSearchProgressDialog
import exh.recs.batch.SearchStatus
import exh.source.MERGED_SOURCE_ID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.feature.migration.config.MigrationConfigScreen
import mihon.feature.tutorial.EggikuTutorial
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.LocalGlibGlorb
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

data object LibraryTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = LibraryTab

    override val options: TabOptions
        @Composable
        get() {
            return TabOptions(
                index = 0u,
                // KMK -->
                title = if (EggikuOffline.shelfActive.collectAsState().value) {
                    stringResource(KMR.strings.offline_tab_shelf)
                } else {
                    // KMK <--
                    stringResource(MR.strings.label_library)
                    // KMK -->
                },
                icon = rememberVectorPainter(
                    if (LocalGlibGlorb.current) EggikuTabIcons.Alien.Library else EggikuTabIcons.Library,
                ),
                // KMK <--
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        requestOpenSettingsSheet()
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current

        val screenModel = rememberScreenModel { LibraryScreenModel() }
        val settingsScreenModel = rememberScreenModel { LibrarySettingsScreenModel() }
        val state by screenModel.state.collectAsState()

        val snackbarHostState = remember { SnackbarHostState() }
        // KMK -->
        var eggikuSelectByRule by remember { mutableStateOf(false) }
        var eggikuBulkEdit by remember { mutableStateOf(false) }
        val libraryDisplayMode by remember { Injekt.get<LibraryPreferences>().displayMode() }.collectAsState()
        // KMK <--

        // KMK -->
        // Offline mode: the Offline shelf takes the library's place
        val offlineShelf by EggikuOffline.shelfActive.collectAsState()
        if (offlineShelf && !state.isLoading) {
            EggikuOfflineShelf(
                library = state.libraryData.favorites.map { it.libraryManga },
                categories = state.libraryData.categories,
                onOpenManga = { navigator.push(MangaScreen(it)) },
                onRead = { mangaId, chapterId ->
                    context.startActivity(ReaderActivity.newIntent(context, mangaId, chapterId))
                },
            )
            return
        }
        // KMK <--

        val onClickRefresh: (Category?) -> Boolean = { category ->
            // SY -->
            val started = LibraryUpdateJob.startNow(
                context = context,
                category = if (
                    state.groupType == LibraryGroup.BY_DEFAULT &&
                    // KMK -->
                    // Refreshing the Smart tab updates the whole library
                    category?.id != EggikuSmart.TAB_ID
                    // KMK <--
                ) {
                    category
                } else {
                    null
                },
                group = state.groupType,
                groupExtra = when (state.groupType) {
                    LibraryGroup.BY_DEFAULT -> null
                    LibraryGroup.BY_SOURCE, LibraryGroup.BY_TRACK_STATUS -> category?.id?.toString()
                    LibraryGroup.BY_STATUS -> category?.id?.minus(1)?.toString()
                    else -> null
                },
            )
            // SY <--
            scope.launch {
                val msgRes = when {
                    !started -> MR.strings.update_already_running
                    category != null -> MR.strings.updating_category
                    else -> MR.strings.updating_library
                }
                snackbarHostState.showSnackbar(context.stringResource(msgRes))
            }
            started
        }

        Scaffold(
            topBar = { scrollBehavior ->
                val title = state.getToolbarTitle(
                    defaultTitle = stringResource(MR.strings.label_library),
                    defaultCategoryTitle = stringResource(MR.strings.label_default),
                    page = state.coercedActiveCategoryIndex,
                )
                LibraryToolbar(
                    hasActiveFilters = state.hasActiveFilters,
                    selectedCount = state.selection.size,
                    title = title,
                    onClickUnselectAll = screenModel::clearSelection,
                    onClickSelectAll = screenModel::selectAll,
                    onClickInvertSelection = screenModel::invertSelection,
                    onClickFilter = screenModel::showSettingsDialog,
                    // KMK -->
                    onClickSelectByRule = { eggikuSelectByRule = true },
                    onClickBulkEdit = { eggikuBulkEdit = true },
                    // KMK <--
                    onClickRefresh = { onClickRefresh(state.activeCategory) },
                    onClickGlobalUpdate = { onClickRefresh(null) },
                    onClickOpenRandomManga = {
                        scope.launch {
                            val randomItem = screenModel.getRandomLibraryItemForCurrentCategory()
                            if (randomItem != null) {
                                navigator.push(MangaScreen(randomItem.libraryManga.manga.id))
                            } else {
                                snackbarHostState.showSnackbar(
                                    context.stringResource(MR.strings.information_no_entries_found),
                                )
                            }
                        }
                    },
                    onClickSyncNow = {
                        if (!SyncDataJob.isRunning(context)) {
                            SyncDataJob.startNow(context, manual = true)
                        } else {
                            context.toast(SYMR.strings.sync_in_progress)
                        }
                    },
                    // SY -->
                    onClickSyncExh = screenModel::openFavoritesSyncDialog.takeIf { state.showSyncExh },
                    isSyncEnabled = state.isSyncEnabled,
                    // SY <--
                    searchQuery = state.searchQuery,
                    onSearchQueryChange = screenModel::search,
                    onInvalidateDownloadCache = { context ->
                        Injekt.get<DownloadCache>().invalidateCache()
                        context.toast(MR.strings.download_cache_invalidated)
                    },
                    // For scroll overlay when no tab
                    scrollBehavior = scrollBehavior.takeIf { !state.showCategoryTabs },
                    // KMK -->
                    isListMode = libraryDisplayMode == LibraryDisplayMode.List,
                    onClickToggleDisplayMode = screenModel::toggleListDisplayMode,
                    // KMK <--
                )
            },
            bottomBar = {
                LibraryBottomActionMenu(
                    visible = state.selectionMode,
                    onChangeCategoryClicked = screenModel::openChangeCategoryDialog,
                    // KMK -->
                    onMarkAsReadClicked = {
                        val count = state.selection.size
                        screenModel.markReadSelection(true)
                        scope.launch {
                            showUndoSnackbar(
                                snackbarHostState,
                                context.stringResource(KMR.strings.undo_marked_read, count),
                                context.stringResource(MR.strings.action_undo),
                                screenModel::undoMarkRead,
                            )
                        }
                    },
                    onMarkAsUnreadClicked = {
                        val count = state.selection.size
                        screenModel.markReadSelection(false)
                        scope.launch {
                            showUndoSnackbar(
                                snackbarHostState,
                                context.stringResource(KMR.strings.undo_marked_unread, count),
                                context.stringResource(MR.strings.action_undo),
                                screenModel::undoMarkRead,
                            )
                        }
                    },
                    // KMK <--
                    onDownloadClicked = screenModel::performDownloadAction
                        .takeIf { state.selectedManga.fastAll { !it.isLocal() } },
                    onDeleteClicked = screenModel::openDeleteMangaDialog,
                    onMigrateClicked = {
                        val selection = state
                            // KMK -->
                            .selectedManga
                            .filterNot { it.source == MERGED_SOURCE_ID }
                            .map { it.id }
                        // KMK <--
                        screenModel.clearSelection()
                        // KMK -->
                        if (selection.isEmpty()) {
                            context.toast(SYMR.strings.no_valid_entry)
                        } else {
                            // KMK <--
                            navigator.push(MigrationConfigScreen(selection))
                        }
                    },
                    // KMK -->
                    onMergeClicked = {
                        if (state.selection.size == 1) {
                            val manga = state.selectedManga.first()
                            // Invoke merging for this manga
                            screenModel.clearSelection()
                            val smartSearchConfig = SourcesScreen.SmartSearchConfig(manga.title, manga.id)
                            navigator.push(SourcesScreen(smartSearchConfig))
                        } else if (state.selection.isNotEmpty()) {
                            // Invoke multiple merge
                            val selectedManga = state.selectedManga
                            screenModel.clearSelection()
                            scope.launchIO {
                                val mergingMangas = selectedManga.filterNot { it.source == MERGED_SOURCE_ID }
                                val mergedMangaId = screenModel.smartSearchMerge(selectedManga.toPersistentList())
                                snackbarHostState.showSnackbar(context.stringResource(SYMR.strings.entry_merged))
                                if (mergedMangaId != null) {
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.stringResource(KMR.strings.action_remove_merged),
                                        actionLabel = context.stringResource(MR.strings.action_remove),
                                        withDismissAction = true,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        screenModel.removeMangas(
                                            mangas = mergingMangas,
                                            deleteFromLibrary = true,
                                            deleteChapters = false,
                                        )
                                    }
                                    navigator.push(MangaScreen(mergedMangaId))
                                } else {
                                    snackbarHostState.showSnackbar(context.stringResource(SYMR.strings.merged_references_invalid))
                                }
                            }
                        } else {
                            screenModel.clearSelection()
                            context.toast(SYMR.strings.no_valid_entry)
                        }
                    },
                    onSelectionUpdateClicked = {
                        val started = screenModel.updateSelectedManga()
                        scope.launch {
                            val msgRes = if (started) {
                                KMR.strings.updating
                            } else {
                                MR.strings.update_already_running
                            }
                            if (started) {
                                screenModel.clearSelection()
                            }
                            snackbarHostState.showSnackbar(context.stringResource(msgRes))
                        }
                    },
                    // KMK <--
                    // SY -->
                    onClickCleanTitles = screenModel::cleanTitles.takeIf { state.showCleanTitles },
                    onClickCollectRecommendations = screenModel::showRecommendationSearchDialog.takeIf { state.selection.size > 1 },
                    onClickAddToMangaDex = screenModel::syncMangaToDex.takeIf { state.showAddToMangadex },
                    onClickResetInfo = screenModel::resetInfo.takeIf { state.showResetInfo },
                    // SY <--
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { contentPadding ->
            when {
                state.isLoading -> {
                    LoadingScreen(Modifier.padding(contentPadding))
                }
                state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty -> {
                    EmptyScreen(
                        stringRes = MR.strings.information_empty_library,
                        modifier = Modifier.padding(contentPadding),
                        actions = persistentListOf(
                            // KMK -->
                            // The Eggiku tour instead of Komikku's getting started page
                            EmptyScreenAction(
                                stringRes = KMR.strings.tutorial_tour_start,
                                icon = Icons.Outlined.School,
                                onClick = { EggikuTutorial.startTour() },
                            ),
                            // KMK <--
                        ),
                    )
                }
                else -> {
                    // KMK -->
                    val resumeReading: (LibraryManga) -> Unit = {
                        scope.launchIO {
                            val chapter = screenModel.getNextUnreadChapter(it.manga)
                            if (chapter != null) {
                                context.startActivity(
                                    ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                )
                            } else {
                                snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
                            }
                        }
                    }
                    val showEggflix by remember {
                        Injekt.get<EggikuWatchPreferences>().showTab().changes()
                    }.collectAsState(initial = true)
                    val showContinueReadingRow by remember {
                        Injekt.get<LibraryPreferences>().showContinueReadingRow().changes()
                    }.collectAsState(initial = true)
                    // KMK <--
                    // KMK -->
                    LaunchedEffect(state.continueReading) {
                        EggikuWidgetBridge.updateContinue(state.continueReading.map { it.libraryManga.id })
                    }
                    // KMK <--
                    LibraryContent(
                        // KMK -->
                        showReadingLists = state.groupType == LibraryGroup.BY_DEFAULT,
                        // KMK <--
                        categories = state.displayedCategories,
                        // KMK -->
                        activeCategoryIndex = state.coercedActiveCategoryIndex,
                        // KMK <--
                        searchQuery = state.searchQuery,
                        selection = state.selection,
                        contentPadding = contentPadding,
                        currentPage = state.coercedActiveCategoryIndex,
                        hasActiveFilters = state.hasActiveFilters,
                        showPageTabs = state.showCategoryTabs || !state.searchQuery.isNullOrEmpty(),
                        onChangeCurrentPage = screenModel::updateActiveCategoryIndex,
                        onClickManga = { navigator.push(MangaScreen(it)) },
                        // KMK -->
                        onContinueReadingClicked = resumeReading.takeIf { state.showMangaContinueButton },
                        // KMK <--
                        onToggleSelection = screenModel::toggleSelection,
                        onToggleRangeSelection = { category, manga ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            screenModel.toggleRangeSelection(category, manga)
                        },
                        onRefresh = { onClickRefresh(state.activeCategory) },
                        onGlobalSearchClicked = {
                            navigator.push(GlobalSearchScreen(screenModel.state.value.searchQuery ?: ""))
                        },
                        getItemCountForCategory = { state.getItemCountForCategory(it) },
                        getDisplayMode = { screenModel.getDisplayMode() },
                        getColumnsForOrientation = { screenModel.getColumnsForOrientation(it) },
                        getItemsForCategory = { state.getItemsForCategory(it) },
                        // KMK -->
                        continueReadingItems = state.continueReading.takeIf {
                            showContinueReadingRow && state.searchQuery.isNullOrEmpty() && !state.selectionMode
                        }.orEmpty(),
                        onResumeReading = resumeReading,
                        cookingItems = state.cooking.takeIf {
                            showContinueReadingRow && state.searchQuery.isNullOrEmpty() && !state.selectionMode
                        }.orEmpty(),
                        eggflixButton = {
                            if (showEggflix && state.searchQuery.isNullOrEmpty() && !state.selectionMode) {
                                EggflixLibraryButton(onClick = { navigator.push(EggflixScreen()) })
                            }
                        },
                        // KMK <--
                    )
                }
            }
        }

        val onDismissRequest = screenModel::closeDialog
        when (val dialog = state.dialog) {
            is LibraryScreenModel.Dialog.SettingsSheet -> run {
                LibrarySettingsDialog(
                    onDismissRequest = onDismissRequest,
                    screenModel = settingsScreenModel,
                    category = state.activeCategory,
                    // SY -->
                    hasCategories = state.libraryData.categories.fastAny { !it.isSystemCategory },
                    // SY <--
                    // KMK -->
                    categories = state.libraryData.categories.filterNot(Category::isSystemCategory),
                    // KMK <--
                )
            }
            is LibraryScreenModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        // KMK -->
                        // screenModel.clearSelection()
                        // KMK <--
                        navigator.push(CategoryScreen())
                    },
                    onConfirm = { include, exclude ->
                        screenModel.clearSelection()
                        screenModel.setMangaCategories(dialog.manga, include, exclude)
                    },
                )
            }
            is LibraryScreenModel.Dialog.DeleteManga -> {
                DeleteLibraryMangaDialog(
                    containsLocalManga = dialog.manga.any(Manga::isLocal),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { deleteManga, deleteChapter ->
                        screenModel.removeMangas(dialog.manga, deleteManga, deleteChapter)
                        screenModel.clearSelection()
                        // KMK -->
                        if (deleteManga) {
                            val ids = dialog.manga.map { it.id }
                            scope.launch {
                                showUndoSnackbar(
                                    snackbarHostState,
                                    context.stringResource(KMR.strings.undo_removed_from_library, ids.size),
                                    context.stringResource(MR.strings.action_undo),
                                ) { screenModel.restoreToLibrary(ids) }
                            }
                        }
                        // KMK <--
                    },
                )
            }
            // SY -->
            LibraryScreenModel.Dialog.SyncFavoritesWarning -> {
                SyncFavoritesWarningDialog(
                    onDismissRequest = onDismissRequest,
                    onAccept = {
                        onDismissRequest()
                        screenModel.onAcceptSyncWarning()
                    },
                )
            }
            LibraryScreenModel.Dialog.SyncFavoritesConfirm -> {
                SyncFavoritesConfirmDialog(
                    onDismissRequest = onDismissRequest,
                    onAccept = {
                        onDismissRequest()
                        screenModel.runSync()
                    },
                )
            }
            is LibraryScreenModel.Dialog.RecommendationSearchSheet -> {
                RecommendationSearchBottomSheetDialog(
                    onDismissRequest = onDismissRequest,
                    onSearchRequest = {
                        onDismissRequest()
                        screenModel.clearSelection()
                        screenModel.runRecommendationSearch(dialog.manga)
                    },
                )
            }
            // SY <--
            null -> {}
        }

        // SY -->
        SyncFavoritesProgressDialog(
            status = screenModel.favoritesSync.status.collectAsState().value,
            setStatusIdle = { screenModel.favoritesSync.status.value = FavoritesSyncStatus.Idle },
            openManga = { navigator.push(MangaScreen(it)) },
        )

        RecommendationSearchProgressDialog(
            status = screenModel.recommendationSearch.status.collectAsState().value,
            setStatusIdle = { screenModel.recommendationSearch.status.value = SearchStatus.Idle },
            setStatusCancelling = { screenModel.recommendationSearch.status.value = SearchStatus.Cancelling },
        )
        // SY <--

        // KMK -->
        if (eggikuSelectByRule) {
            EggikuSelectByRuleDialog(
                hasSelection = state.selection.isNotEmpty(),
                onDismiss = { eggikuSelectByRule = false },
                onPick = { rule ->
                    eggikuSelectByRule = false
                    val selected = state.selectedManga
                    val ids = EggikuBulkEdit.select(
                        items = screenModel.eggikuVisibleItems(),
                        rule = rule,
                        selectedSources = selected.map { it.source }.toSet(),
                    )
                    screenModel.eggikuSelect(ids)
                    scope.launch {
                        snackbarHostState.showSnackbar(context.stringResource(KMR.strings.bulk_selected, ids.size))
                    }
                },
            )
        }
        if (eggikuBulkEdit) {
            EggikuBulkEditDialog(
                count = state.selection.size,
                onDismiss = { eggikuBulkEdit = false },
                onApply = { action ->
                    eggikuBulkEdit = false
                    val selection = state.selection.mapNotNull { state.libraryData.favoritesById[it]?.libraryManga }
                    val snapshot = EggikuBulkEdit.apply(selection, action)
                    screenModel.clearSelection()
                    scope.launch {
                        showUndoSnackbar(
                            snackbarHostState,
                            context.stringResource(KMR.strings.bulk_done, selection.size),
                            context.stringResource(MR.strings.action_undo),
                            snapshot::restore,
                        )
                    }
                },
            )
        }
        // KMK <--

        BackHandler(enabled = state.selectionMode || state.searchQuery != null) {
            when {
                state.selectionMode -> screenModel.clearSelection()
                state.searchQuery != null -> screenModel.search(null)
            }
        }

        LaunchedEffect(state.selectionMode, state.dialog) {
            HomeScreen.showBottomNav(!state.selectionMode)
        }

        LaunchedEffect(state.isLoading) {
            if (!state.isLoading) {
                (context as? MainActivity)?.ready = true

                // AM (DISCORD) -->
                with(DiscordRPCService) {
                    discordScope.launchIO { setScreen(context, DiscordScreen.LIBRARY) }
                }
                // <-- AM (DISCORD)
            }
        }

        // SY -->
        val recSearchState by screenModel.recommendationSearch.status.collectAsState()
        LaunchedEffect(recSearchState) {
            when (val current = recSearchState) {
                is SearchStatus.Finished.WithResults -> {
                    RecommendsScreen.Args.MergedSourceMangas(current.results)
                        .let(::RecommendsScreen)
                        .let(navigator::push)

                    screenModel.recommendationSearch.status.value = SearchStatus.Idle
                }
                is SearchStatus.Finished.WithoutResults -> {
                    context.toast(SYMR.strings.rec_no_results)
                    screenModel.recommendationSearch.status.value = SearchStatus.Idle
                }
                is SearchStatus.Cancelling -> {
                    screenModel.cancelRecommendationSearch()
                    screenModel.recommendationSearch.status.value = SearchStatus.Idle
                }
                else -> {}
            }
        }
        // SY <--

        LaunchedEffect(Unit) {
            launch { queryEvent.receiveAsFlow().collect(screenModel::search) }
            launch { requestSettingsSheetEvent.receiveAsFlow().collectLatest { screenModel.showSettingsDialog() } }
        }
    }

    // For invoking search from other screen
    private val queryEvent = Channel<String>()
    suspend fun search(query: String) = queryEvent.send(query)

    // For opening settings sheet in LibraryController
    private val requestSettingsSheetEvent = Channel<Unit>()
    private suspend fun requestOpenSettingsSheet() = requestSettingsSheetEvent.send(Unit)
}

// KMK -->
private suspend fun showUndoSnackbar(
    snackbarHostState: SnackbarHostState,
    message: String,
    undoLabel: String,
    onUndo: () -> Unit,
) {
    val result = snackbarHostState.showSnackbar(
        message = message,
        actionLabel = undoLabel,
        withDismissAction = true,
        duration = SnackbarDuration.Long,
    )
    if (result == SnackbarResult.ActionPerformed) onUndo()
}
// KMK <--

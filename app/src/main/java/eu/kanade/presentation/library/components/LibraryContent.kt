package eu.kanade.presentation.library.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.tachiyomi.ui.library.LibraryItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.growIn
import tachiyomi.presentation.core.components.material.shrinkOut
import tachiyomi.presentation.core.components.material.slideIn
import tachiyomi.presentation.core.components.material.slideOut
import kotlin.time.Duration.Companion.seconds

@Composable
fun LibraryContent(
    // KMK -->
    showReadingLists: Boolean,
    // KMK <--
    categories: List<Category>,
    // KMK -->
    activeCategoryIndex: Int,
    // KMK <--
    searchQuery: String?,
    selection: Set<Long>,
    contentPadding: PaddingValues,
    currentPage: Int,
    hasActiveFilters: Boolean,
    showPageTabs: Boolean,
    onChangeCurrentPage: (Int) -> Unit,
    onClickManga: (Long) -> Unit,
    onContinueReadingClicked: ((LibraryManga) -> Unit)?,
    onToggleSelection: (Category, LibraryManga) -> Unit,
    onToggleRangeSelection: (Category, LibraryManga) -> Unit,
    onRefresh: () -> Boolean,
    onGlobalSearchClicked: () -> Unit,
    getItemCountForCategory: (Category) -> Int?,
    getDisplayMode: (Int) -> PreferenceMutableState<LibraryDisplayMode>,
    getColumnsForOrientation: (Boolean) -> PreferenceMutableState<Int>,
    getItemsForCategory: (Category) -> List<LibraryItem>,
    // KMK -->
    continueReadingItems: List<LibraryItem> = emptyList(),
    cookingItems: List<LibraryItem> = emptyList(),
    onResumeReading: (LibraryManga) -> Unit = {},
    // The EggFlix button, at the very top
    eggflixButton: @Composable () -> Unit = {},
    // KMK <--
) {
    // KMK -->
    // The Continue reading and Cooking rows slide up out of the way while you scroll down the
    // library, and come back once you scroll back up to the top
    var showTopRows by remember { mutableStateOf(true) }
    val topRowsScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f) showTopRows = false
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f) showTopRows = true
                return Offset.Zero
            }
        }
    }
    // KMK <--
    Column(
        modifier = Modifier
            .padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            )
            // KMK -->
            .nestedScroll(topRowsScroll),
        // KMK <--
    ) {
        val pagerState = rememberPagerState(currentPage) { categories.size }
        // KMK -->
        var colorPickFor by remember { mutableStateOf<Category?>(null) }
        colorPickFor?.let { category ->
            EggikuCategoryColorDialog(category = category, onDismiss = { colorPickFor = null })
        }
        // KMK <--

        val scope = rememberCoroutineScope()
        var isRefreshing by remember(pagerState.currentPage) { mutableStateOf(false) }
        // KMK -->
        val gui = eggikuGui
        // Aurora shows every category as a shelf; "See all" opens one as the usual pages
        var auroraSeeAll by rememberSaveable { mutableStateOf(false) }
        val auroraShelves = gui == EggikuGui.AURORA && !auroraSeeAll && searchQuery.isNullOrEmpty()
        BackHandler(enabled = gui == EggikuGui.AURORA && auroraSeeAll) { auroraSeeAll = false }
        val onMangaClick: (Category, LibraryManga) -> Unit = { category, manga ->
            if (selection.isNotEmpty()) {
                onToggleSelection(category, manga)
            } else {
                onClickManga(manga.manga.id)
            }
        }
        if (auroraShelves) {
            AuroraShelves(
                categories = categories,
                getItemsForCategory = getItemsForCategory,
                getItemCountForCategory = getItemCountForCategory,
                selection = selection,
                onClick = onMangaClick,
                onLongClick = onToggleRangeSelection,
                onSeeAll = { page ->
                    auroraSeeAll = true
                    scope.launch { pagerState.scrollToPage(page) }
                },
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                header = {
                    eggflixButton()
                    AuroraHero(items = continueReadingItems, onResume = onResumeReading, onOpen = onClickManga)
                    CookingRow(items = cookingItems, onOpen = onClickManga)
                },
            )
            LaunchedEffect(pagerState.currentPage) { onChangeCurrentPage(pagerState.currentPage) }
            return@Column
        }
        // KMK <--

        // KMK -->
        val motion = LocalEggikuMotion.current
        AnimatedVisibility(
            visible = showTopRows,
            enter = motion.growIn() + motion.slideIn { -it / 2 },
            exit = motion.shrinkOut() + motion.slideOut { -it / 2 },
        ) {
            Column {
                eggflixButton()
                // KMK -->
                // Each GUI's take on "pick up where you left off"
                when (gui) {
                    EggikuGui.FLOATING_ISLANDS -> IslandsPickUpCard(
                        items = continueReadingItems,
                        onResume = onResumeReading,
                        onOpen = onClickManga,
                    )
                    EggikuGui.AURORA -> Unit
                    EggikuGui.CUSTOM -> ContinueReadingRow(
                        items = continueReadingItems,
                        onResume = onResumeReading,
                        onOpen = onClickManga,
                    )
                }
                // KMK <--
                CookingRow(
                    items = cookingItems,
                    onOpen = onClickManga,
                )
            }
        }
        // KMK <--

        if (showPageTabs && categories.isNotEmpty() && (categories.size > 1 || !categories.first().isSystemCategory)) {
            LaunchedEffect(categories) {
                // KMK -->
                val targetPage = when {
                    categories.isEmpty() -> 0
                    activeCategoryIndex != pagerState.currentPage -> activeCategoryIndex.coerceAtMost(categories.size - 1)
                    pagerState.currentPage >= categories.size -> categories.size - 1
                    else -> pagerState.currentPage
                }
                if (targetPage != pagerState.currentPage) {
                    pagerState.scrollToPage(targetPage)
                }
                // KMK <--
            }
            // KMK -->
            EggikuCategoryPills(
                categories = categories,
                pagerState = pagerState,
                getItemCountForCategory = getItemCountForCategory,
                onTabItemClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(it)
                    }
                },
                onLongClickCategory = { colorPickFor = it },
            )
            // KMK <--
        }

        PullRefresh(
            refreshing = isRefreshing,
            enabled = selection.isEmpty(),
            onRefresh = {
                val started = onRefresh()
                if (!started) return@PullRefresh
                scope.launch {
                    // Fake refresh status but hide it after a second as it's a long running task
                    isRefreshing = true
                    delay(1.seconds)
                    isRefreshing = false
                }
            },
        ) {
            LibraryPager(
                // KMK -->
                showReadingLists = showReadingLists,
                // KMK <--
                state = pagerState,
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                hasActiveFilters = hasActiveFilters,
                selection = selection,
                searchQuery = searchQuery,
                onGlobalSearchClicked = onGlobalSearchClicked,
                getCategoryForPage = { page -> categories[page] },
                getDisplayMode = getDisplayMode,
                getColumnsForOrientation = getColumnsForOrientation,
                getItemsForCategory = getItemsForCategory,
                // KMK -->
                onClickManga = onMangaClick,
                // KMK <--
                onLongClickManga = onToggleRangeSelection,
                onClickContinueReading = onContinueReadingClicked,
            )
        }

        LaunchedEffect(pagerState.currentPage) {
            onChangeCurrentPage(pagerState.currentPage)
        }
    }
}

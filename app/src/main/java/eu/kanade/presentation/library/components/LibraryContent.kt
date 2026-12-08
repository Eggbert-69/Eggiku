package eu.kanade.presentation.library.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import tachiyomi.presentation.core.components.material.EggikuLayout
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.eggikuLayout
import tachiyomi.presentation.core.components.material.glass
import kotlin.time.Duration.Companion.seconds

@Composable
fun LibraryContent(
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
        val layout = eggikuLayout
        var isRefreshing by remember(pagerState.currentPage) { mutableStateOf(false) }

        // KMK -->
        AnimatedVisibility(
            visible = showTopRows,
            enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) +
                slideInVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) { -it / 2 } +
                fadeIn(tween(180)),
            exit = shrinkVertically(tween(220)) +
                slideOutVertically(tween(220)) { -it / 2 } +
                fadeOut(tween(160)),
        ) {
            Column {
                // Each GUI's big Library title
                EggikuLibraryHeader(layout = layout)
                ContinueReadingRow(
                    items = continueReadingItems,
                    onResume = onResumeReading,
                    onOpen = onClickManga,
                )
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
            // Ink: text tabs on a thin line; Aurora: one segmented glass control; the rest: colour pills
            val onCategoryClick: (Int) -> Unit = {
                scope.launch {
                    pagerState.animateScrollToPage(it)
                }
            }
            when {
                layout.isInk -> EggikuInkCategoryTabs(
                    categories = categories,
                    pagerState = pagerState,
                    getItemCountForCategory = getItemCountForCategory,
                    onTabItemClick = onCategoryClick,
                    onLongClickCategory = { colorPickFor = it },
                )
                layout == EggikuLayout.AURORA -> EggikuSegmentedCategories(
                    categories = categories,
                    pagerState = pagerState,
                    getItemCountForCategory = getItemCountForCategory,
                    onTabItemClick = onCategoryClick,
                    onLongClickCategory = { colorPickFor = it },
                )
                else -> EggikuCategoryPills(
                    categories = categories,
                    pagerState = pagerState,
                    getItemCountForCategory = getItemCountForCategory,
                    onTabItemClick = onCategoryClick,
                    onLongClickCategory = { colorPickFor = it },
                )
            }
            // KMK <--
        }

        PullRefresh(
            // KMK -->
            // Aurora GUIs: your series sit together in one frosted panel
            modifier = if (layout == EggikuLayout.AURORA) {
                Modifier
                    .padding(start = 8.dp, top = 4.dp, end = 8.dp)
                    .glass(
                        shape = RoundedCornerShape(
                            topStart = LocalEggikuCorners.current.bar,
                            topEnd = LocalEggikuCorners.current.bar,
                        ),
                    )
            } else {
                Modifier
            },
            // KMK <--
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
                onClickManga = { category, manga ->
                    if (selection.isNotEmpty()) {
                        onToggleSelection(category, manga)
                    } else {
                        onClickManga(manga.manga.id)
                    }
                },
                onLongClickManga = onToggleRangeSelection,
                onClickContinueReading = onContinueReadingClicked,
            )
        }

        LaunchedEffect(pagerState.currentPage) {
            onChangeCurrentPage(pagerState.currentPage)
        }
    }
}

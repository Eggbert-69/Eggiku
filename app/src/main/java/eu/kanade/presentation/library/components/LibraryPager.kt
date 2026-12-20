package eu.kanade.presentation.library.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.tachiyomi.data.smart.EggikuSmart
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import eu.kanade.tachiyomi.ui.library.LibraryItem
import kotlinx.coroutines.delay
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.plus

@Composable
fun LibraryPager(
    // KMK -->
    showReadingLists: Boolean,
    // KMK <--
    state: PagerState,
    contentPadding: PaddingValues,
    hasActiveFilters: Boolean,
    selection: Set<Long>,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    getCategoryForPage: (Int) -> Category,
    getDisplayMode: (Int) -> PreferenceMutableState<LibraryDisplayMode>,
    getColumnsForOrientation: (Boolean) -> PreferenceMutableState<Int>,
    getItemsForCategory: (Category) -> List<LibraryItem>,
    onClickManga: (Category, LibraryManga) -> Unit,
    onLongClickManga: (Category, LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
) {
    // KMK -->
    val lockedCategories by remember { EggikuCategoryLock.lockedCategories().changes() }
        .collectAsState(EggikuCategoryLock.lockedCategories().get())
    val unlockedUntil by EggikuCategoryLock.unlockedState.collectAsState()
    LaunchedEffect(unlockedUntil) {
        val remaining = unlockedUntil - System.currentTimeMillis()
        if (unlockedUntil != Long.MAX_VALUE && remaining > 0) {
            delay(remaining)
            EggikuCategoryLock.lockNow()
        }
    }
    // KMK <--
    HorizontalPager(
        modifier = Modifier.fillMaxSize(),
        state = state,
        verticalAlignment = Alignment.Top,
    ) { page ->
        if (page !in ((state.currentPage - 1)..(state.currentPage + 1))) {
            // To make sure only one offscreen page is being composed
            return@HorizontalPager
        }
        val category = getCategoryForPage(page)
        // KMK -->
        if (category.id.toString() in lockedCategories && System.currentTimeMillis() >= unlockedUntil) {
            EggikuLockedCategory(categoryName = category.name, contentPadding = contentPadding)
            return@HorizontalPager
        }
        // KMK -->
        val grid = androidx.compose.runtime.saveable.rememberSaveable(category.id) { androidx.compose.runtime.mutableStateOf(false) }
        if (showReadingLists && !hasActiveFilters && searchQuery.isNullOrBlank() && selection.isEmpty()) {
            val lists by eu.kanade.tachiyomi.ui.library.EggikuLists.lists.collectAsState(emptyList())
            val list = lists.find { it.category_id == category.id }
            if (list != null) {
                if (!grid.value) {
                    eu.kanade.tachiyomi.ui.library.ReadingOrder(list, contentPadding, onDeleted = {}, onSeries = { grid.value = true })
                    return@HorizontalPager
                }
            }
        }
        // KMK <--
        if (category.id == EggikuSmart.TAB_ID) {
            EggikuSmartTab(
                items = getItemsForCategory(category),
                contentPadding = contentPadding,
                onClickManga = { onClickManga(category, it) },
                onLongClickManga = { onLongClickManga(category, it) },
            )
            return@HorizontalPager
        }
        // KMK <--
        val items = getItemsForCategory(category)

        if (items.isEmpty()) {
            LibraryPagerEmptyScreen(
                searchQuery = searchQuery,
                hasActiveFilters = hasActiveFilters,
                contentPadding = contentPadding,
                onGlobalSearchClicked = onGlobalSearchClicked,
            )
            return@HorizontalPager
        }

        val displayMode by getDisplayMode(page)
        val columns by if (displayMode != LibraryDisplayMode.List) {
            val configuration = LocalConfiguration.current
            val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

            remember(isLandscape) { getColumnsForOrientation(isLandscape) }
        } else {
            remember { mutableIntStateOf(0) }
        }

        val onClickManga: (LibraryManga) -> Unit = { onClickManga(category, it) }
        val onLongClickManga: (LibraryManga) -> Unit = { onLongClickManga(category, it) }

        // KMK -->
        Column(Modifier.fillMaxSize()) {
            if (grid.value && selection.isEmpty()) {
                androidx.compose.material3.TextButton(onClick = { grid.value = false }) {
                    androidx.compose.material3.Text(tachiyomi.presentation.core.i18n.stringResource(tachiyomi.i18n.kmk.KMR.strings.eggiku_rl_order))
                }
            }
            // KMK <--
            when (displayMode) {
                LibraryDisplayMode.List -> {
                    LibraryList(
                        items = items,
                        contentPadding = contentPadding,
                        selection = selection,
                        onClick = onClickManga,
                        onLongClick = onLongClickManga,
                        onClickContinueReading = onClickContinueReading,
                        searchQuery = searchQuery,
                        onGlobalSearchClicked = onGlobalSearchClicked,
                    )
                }
                LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> {
                    LibraryCompactGrid(
                        items = items,
                        showTitle = displayMode is LibraryDisplayMode.CompactGrid,
                        columns = columns,
                        contentPadding = contentPadding,
                        selection = selection,
                        onClick = onClickManga,
                        onLongClick = onLongClickManga,
                        onClickContinueReading = onClickContinueReading,
                        searchQuery = searchQuery,
                        onGlobalSearchClicked = onGlobalSearchClicked,
                    )
                }
                LibraryDisplayMode.ComfortableGrid -> {
                    LibraryComfortableGrid(
                        items = items,
                        columns = columns,
                        contentPadding = contentPadding,
                        selection = selection,
                        onClick = onClickManga,
                        onLongClick = onLongClickManga,
                        onClickContinueReading = onClickContinueReading,
                        searchQuery = searchQuery,
                        onGlobalSearchClicked = onGlobalSearchClicked,
                    )
                }
                // KMK -->
                LibraryDisplayMode.ComfortableGridPanorama -> {
                    LibraryComfortableGrid(
                        items = items,
                        columns = columns,
                        contentPadding = contentPadding,
                        selection = selection,
                        onClick = onClickManga,
                        onLongClick = onLongClickManga,
                        onClickContinueReading = onClickContinueReading,
                        searchQuery = searchQuery,
                        onGlobalSearchClicked = onGlobalSearchClicked,
                        usePanoramaCover = true,
                    )
                }
                // KMK <--
            }
            // KMK -->
        }
        // KMK <--
    }
}

@Composable
private fun LibraryPagerEmptyScreen(
    searchQuery: String?,
    hasActiveFilters: Boolean,
    contentPadding: PaddingValues,
    onGlobalSearchClicked: () -> Unit,
) {
    val msg = when {
        !searchQuery.isNullOrEmpty() -> MR.strings.no_results_found
        hasActiveFilters -> MR.strings.error_no_match
        else -> MR.strings.information_no_manga_category
    }

    Column(
        modifier = Modifier
            .padding(contentPadding + PaddingValues(8.dp))
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        if (!searchQuery.isNullOrEmpty()) {
            GlobalSearchItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally),
                searchQuery = searchQuery,
                onClick = onGlobalSearchClicked,
            )
        }

        EmptyScreen(
            stringRes = msg,
            modifier = Modifier.weight(1f),
        )
    }
}

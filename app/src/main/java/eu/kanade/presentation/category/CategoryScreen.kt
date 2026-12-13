package eu.kanade.presentation.category

// KMK -->
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.components.CategoryFloatingActionButton
import eu.kanade.presentation.category.components.CategoryListItem
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.ui.category.CategoryScreenState
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import kotlinx.collections.immutable.ImmutableList
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.topSmallPaddingValues
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.plus
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
// KMK <--

@Composable
fun CategoryScreen(
    state: CategoryScreenState.Success,
    onClickCreate: () -> Unit,
    onClickRename: (Category) -> Unit,
    onClickDelete: (Category) -> Unit,
    onChangeOrder: (Category, Int) -> Unit,
    // KMK -->
    onClickHide: (Category) -> Unit,
    onSmartShelves: () -> Unit,
    // KMK <--
    navigateUp: () -> Unit,
) {
    val lazyListState = rememberLazyListState()
    // KMK -->
    val gui = eggikuGui
    val styled = gui == EggikuGui.FLOATING_ISLANDS || gui == EggikuGui.AURORA
    // KMK <--
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.action_edit_categories),
                navigateUp = navigateUp,
                // KMK -->
                actions = {
                    if (styled) {
                        IconButton(onClick = onSmartShelves) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = stringResource(KMR.strings.smart_edit))
                        }
                    }
                },
                // KMK <--
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            CategoryFloatingActionButton(
                lazyListState = lazyListState,
                onCreate = onClickCreate,
            )
        },
    ) { paddingValues ->
        if (state.isEmpty) {
            EmptyScreen(
                stringRes = MR.strings.information_empty_category,
                modifier = Modifier.padding(paddingValues),
            )
            return@Scaffold
        }

        // KMK -->
        val locked = if (styled) {
            val preference = remember { EggikuCategoryLock.lockedCategories() }
            val ids by remember(preference) { preference.changes() }.collectAsState(preference.get())
            remember(ids) { ids.mapNotNull(String::toLongOrNull).toSet() }
        } else {
            emptySet()
        }
        val library = if (styled) {
            val flow = remember { Injekt.get<GetLibraryManga>().subscribe() }
            val entries by flow.collectAsState(emptyList())
            remember(entries) {
                entries.flatMap { entry -> entry.categories.map { it to entry } }
                    .groupBy({ it.first }, { it.second })
            }
        } else {
            emptyMap()
        }
        // KMK <--
        CategoryContent(
            // KMK -->
            styled = styled,
            aurora = gui == EggikuGui.AURORA,
            library = library,
            locked = locked,
            // KMK <--
            categories = state.categories,
            lazyListState = lazyListState,
            paddingValues = paddingValues,
            onClickRename = onClickRename,
            onClickDelete = onClickDelete,
            onChangeOrder = onChangeOrder,
            // KMK -->
            onClickHide = onClickHide,
            // KMK <--
        )
    }
}

@Composable
private fun CategoryContent(
    categories: ImmutableList<Category>,
    // KMK -->
    styled: Boolean,
    aurora: Boolean,
    library: Map<Long, List<LibraryManga>>,
    locked: Set<Long>,
    // KMK <--
    lazyListState: LazyListState,
    paddingValues: PaddingValues,
    onClickRename: (Category) -> Unit,
    onClickDelete: (Category) -> Unit,
    onChangeOrder: (Category, Int) -> Unit,
    // KMK -->
    onClickHide: (Category) -> Unit,
    // KMK <--
) {
    // KMK -->
    fun Category.section() = when {
        id in locked -> 2
        hidden -> 1
        else -> 0
    }

    val categoriesState = remember(styled, locked) {
        (if (styled) categories.sortedBy { it.section() } else categories).toMutableStateList()
    }

    fun move(from: Int, to: Int) {
        if (from == to || from !in categoriesState.indices || to !in categoriesState.indices) return
        val source = categoriesState[from]
        val target = categoriesState[to]
        if (styled && source.section() != target.section()) return
        val destination = if (styled) {
            val order = categoriesState.sortedBy { it.order }.toMutableList()
            val index = order.indexOf(target)
            order.add(index, order.removeAt(order.indexOf(source)))
            order.forEachIndexed { position, category ->
                val displayed = categoriesState.indexOf(category)
                categoriesState[displayed] = category.copy(order = position.toLong())
            }
            index
        } else {
            to
        }
        val item = categoriesState.removeAt(from)
        categoriesState.add(to, item)
        onChangeOrder(item, destination)
    }

    val listPadding = paddingValues + topSmallPaddingValues + PaddingValues(horizontal = MaterialTheme.padding.medium) +
        PaddingValues(bottom = if (styled) 72.dp else 0.dp)
    if (aurora) {
        val gridState = rememberLazyGridState()
        val reorderableGrid = rememberReorderableLazyGridState(gridState, paddingValues) { from, to ->
            move(categoriesState.indexOfFirst { it.key == from.key }, categoriesState.indexOfFirst { it.key == to.key })
        }
        LaunchedEffect(categories, locked, reorderableGrid.isAnyItemDragging) {
            if (!reorderableGrid.isAnyItemDragging) {
                categoriesState.clear()
                categoriesState.addAll(categories.sortedBy { it.section() })
            }
        }
        val heroId = categoriesState.firstOrNull { it.section() == 0 }?.id
        val sections = categoriesState.groupBy { it.section() }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                state = gridState,
                contentPadding = listPadding,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                sections.forEach { (section, entries) ->
                    if (section != 0) {
                        item(key = "category-section-$section", span = { GridItemSpan(maxLineSpan) }) {
                            CategorySectionHeading(locked = section == 2)
                        }
                    }
                    items(
                        items = entries,
                        key = { it.key },
                        span = { GridItemSpan(if (it.id == heroId) maxLineSpan else 1) },
                    ) { category ->
                        ReorderableItem(reorderableGrid, category.key) {
                            CategoryListItem(
                                modifier = Modifier.animateItem(),
                                category = category,
                                onRename = { onClickRename(category) },
                                onDelete = { onClickDelete(category) },
                                onHide = { onClickHide(category) },
                                shelf = library[category.id].orEmpty(),
                                hero = category.id == heroId,
                                tile = category.id != heroId,
                                locked = category.id in locked,
                            )
                        }
                    }
                }
            }
        }
        return
    }
    // KMK <--

    val reorderableState = rememberReorderableLazyListState(lazyListState, paddingValues) { from, to ->
        // KMK -->
        move(from.index, to.index)
        // KMK <--
    }

    // KMK -->
    LaunchedEffect(categories, styled, locked, styled && reorderableState.isAnyItemDragging) {
        // KMK <--
        if (!reorderableState.isAnyItemDragging) {
            categoriesState.clear()
            // KMK -->
            categoriesState.addAll(if (styled) categories.sortedBy { it.section() } else categories)
            // KMK <--
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = lazyListState,
        // KMK -->
        contentPadding = listPadding,
        // KMK <--
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        // KMK -->
        horizontalAlignment = if (styled) Alignment.CenterHorizontally else Alignment.Start,
        // KMK <--
    ) {
        items(
            items = categoriesState,
            key = { category -> category.key },
        ) { category ->
            ReorderableItem(reorderableState, category.key) {
                // KMK -->
                val section = category.section()
                val showHeading = styled && section != 0 && category.id == categoriesState.firstOrNull { it.section() == section }?.id
                Column(Modifier.animateItem().then(if (styled) Modifier.widthIn(max = 720.dp) else Modifier)) {
                    if (showHeading) CategorySectionHeading(locked = section == 2)
                    // KMK <--
                    CategoryListItem(
                        // KMK -->
                        shelf = library[category.id].orEmpty().takeIf { styled },
                        locked = styled && category.id in locked,
                        // KMK <--
                        category = category,
                        onRename = { onClickRename(category) },
                        onDelete = { onClickDelete(category) },
                        // KMK -->
                        onHide = { onClickHide(category) },
                        // KMK <--
                    )
                    // KMK -->
                }
                // KMK <--
            }
        }
    }
}

// KMK -->
@Composable
private fun CategorySectionHeading(locked: Boolean) {
    Text(
        text = stringResource(if (locked) KMR.strings.pref_locked_categories else KMR.strings.gui_hidden_categories),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(12.dp),
    )
}
// KMK <--

private val Category.key inline get() = "category-$id"

package eu.kanade.presentation.library.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.tachiyomi.ui.library.EggikuDeadSeriesScreen
import eu.kanade.tachiyomi.ui.library.EggikuDuplicatesScreen
import eu.kanade.tachiyomi.ui.library.EggikuForYouScreen
import eu.kanade.tachiyomi.ui.library.EggikuQuickSortScreen
import eu.kanade.tachiyomi.ui.library.EggikuShelvesScreen
import eu.kanade.tachiyomi.ui.library.EggikuSmartRulesScreen
import eu.kanade.tachiyomi.ui.library.EggikuTopShelfScreen
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import mihon.domain.migration.usecases.EggikuMigrationUndo
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active

@Composable
fun LibraryToolbar(
    hasActiveFilters: Boolean,
    selectedCount: Int,
    title: LibraryToolbarTitle,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    onClickFilter: () -> Unit,
    // KMK -->
    onClickSelectByRule: (() -> Unit)? = null,
    onClickBulkEdit: (() -> Unit)? = null,
    // KMK <--
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    onClickSyncNow: () -> Unit,
    // SY -->
    onClickSyncExh: (() -> Unit)?,
    isSyncEnabled: Boolean,
    // SY <--
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?,
    onInvalidateDownloadCache: (Context) -> Unit,
    // KMK -->
    isListMode: Boolean = false,
    onClickToggleDisplayMode: (() -> Unit)? = null,
    // KMK <--
) = when {
    selectedCount > 0 -> LibrarySelectionToolbar(
        selectedCount = selectedCount,
        onClickUnselectAll = onClickUnselectAll,
        onClickSelectAll = onClickSelectAll,
        onClickInvertSelection = onClickInvertSelection,
        // KMK -->
        onClickSelectByRule = onClickSelectByRule,
        onClickBulkEdit = onClickBulkEdit,
        // KMK <--
    )
    else -> LibraryRegularToolbar(
        title = title,
        hasFilters = hasActiveFilters,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onClickFilter = onClickFilter,
        onClickRefresh = onClickRefresh,
        onClickGlobalUpdate = onClickGlobalUpdate,
        onClickOpenRandomManga = onClickOpenRandomManga,
        onClickSyncNow = onClickSyncNow,
        // SY -->
        onClickSyncExh = onClickSyncExh,
        isSyncEnabled = isSyncEnabled,
        // SY <--
        scrollBehavior = scrollBehavior,
        onInvalidateDownloadCache = onInvalidateDownloadCache,
        // KMK -->
        isListMode = isListMode,
        onClickToggleDisplayMode = onClickToggleDisplayMode,
        // KMK <--
    )
}

@Composable
private fun LibraryRegularToolbar(
    title: LibraryToolbarTitle,
    hasFilters: Boolean,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onClickFilter: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    onClickSyncNow: () -> Unit,
    // SY -->
    onClickSyncExh: (() -> Unit)?,
    isSyncEnabled: Boolean,
    // SY <--
    scrollBehavior: TopAppBarScrollBehavior?,
    onInvalidateDownloadCache: (Context) -> Unit,
    // KMK -->
    isListMode: Boolean,
    onClickToggleDisplayMode: (() -> Unit)?,
    // KMK <--
) {
    // KMK -->
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    // KMK <--
    val context = LocalContext.current
    SearchToolbar(
        titleContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title.text,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, false),
                    overflow = TextOverflow.Ellipsis,
                )
                if (title.numberOfManga != null) {
                    // KMK -->
                    // A book icon and the count in a pill tinted with the accent color
                    val accent = MaterialTheme.colorScheme.primary
                    Row(
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.35f), CircleShape)
                            .padding(start = 8.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${title.numberOfManga}",
                            color = accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    // KMK <--
                }
            }
        },
        searchQuery = searchQuery,
        onChangeSearchQuery = onSearchQueryChange,
        actions = {
            val filterTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current
            AppBarActions(
                persistentListOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_filter),
                        icon = Icons.Outlined.FilterList,
                        iconTint = filterTint,
                        onClick = onClickFilter,
                    ),
                    // KMK -->
                    // Everything that used to be in the ⋮ menu is in the Library tools sheet now
                    // KMK <--
                ).builder().apply {
                    // KMK -->
                    if (onClickToggleDisplayMode != null) {
                        add(
                            0,
                            AppBar.Action(
                                title = stringResource(
                                    if (isListMode) KMR.strings.action_show_as_grid else KMR.strings.action_show_as_list,
                                ),
                                icon = if (isListMode) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                                onClick = onClickToggleDisplayMode,
                            ),
                        )
                    }
                    // KMK <--
                }.build(),
            )
            // KMK -->
            // KMK -->
            val readingListLabel = stringResource(KMR.strings.eggiku_rl_title)
            val importLabel = stringResource(KMR.strings.eggiku_rl_import_list)
            // KMK <--
            EggikuLibraryToolsButton(
                title = stringResource(KMR.strings.library_tools),
                groups = listOf(
                    EggikuLibraryToolGroup(
                        title = stringResource(KMR.strings.library_tools_update),
                        wide = true,
                        tools = buildList {
                            add(EggikuLibraryTool(Icons.Outlined.Refresh, stringResource(KMR.strings.library_tools_update_all), onClick = onClickGlobalUpdate))
                            add(EggikuLibraryTool(Icons.Outlined.Folder, stringResource(KMR.strings.library_tools_update_category), onClick = onClickRefresh))
                        },
                    ),
                    EggikuLibraryToolGroup(
                        title = stringResource(KMR.strings.library_tools_sync),
                        tools = buildList {
                            // SY -->
                            if (onClickSyncExh != null) {
                                add(EggikuLibraryTool(Icons.Outlined.Sync, stringResource(SYMR.strings.sync_favorites), onClick = onClickSyncExh))
                            }
                            if (isSyncEnabled) {
                                add(EggikuLibraryTool(Icons.Outlined.CloudSync, stringResource(SYMR.strings.sync_library), onClick = onClickSyncNow))
                            }
                            // SY <--
                        },
                    ),
                    // KMK -->
                    EggikuLibraryToolGroup(
                        title = readingListLabel,
                        tools = listOf(
                            EggikuLibraryTool(Icons.Outlined.CollectionsBookmark, readingListLabel, onClick = { navigator?.push(eu.kanade.tachiyomi.ui.library.EggikuListScreen()) }),
                            EggikuLibraryTool(Icons.Outlined.Folder, importLabel, onClick = { navigator?.push(eu.kanade.tachiyomi.ui.library.EggikuListImport()) }),
                        ),
                    ),
                    // KMK <--
                    EggikuLibraryToolGroup(
                        title = stringResource(KMR.strings.library_tools_find),
                        tools = listOf(
                            EggikuLibraryTool(
                                Icons.Outlined.Casino,
                                stringResource(KMR.strings.library_tools_random),
                                stringResource(KMR.strings.library_tools_random_sub),
                                onClickOpenRandomManga,
                            ),
                            EggikuLibraryTool(
                                Icons.Outlined.AutoAwesome,
                                stringResource(KMR.strings.for_you_title),
                                stringResource(KMR.strings.library_tools_for_you_sub),
                            ) { navigator?.push(EggikuForYouScreen()) },
                            EggikuLibraryTool(
                                Icons.Outlined.EmojiEvents,
                                stringResource(KMR.strings.eggiku_top_shelf),
                                stringResource(KMR.strings.library_tools_top_shelf_sub),
                            ) { navigator?.push(EggikuTopShelfScreen()) },
                            EggikuLibraryTool(
                                Icons.Outlined.CollectionsBookmark,
                                stringResource(KMR.strings.shelf_title),
                                stringResource(KMR.strings.library_tools_shelves_sub),
                            ) { navigator?.push(EggikuShelvesScreen()) },
                        ),
                    ),
                    EggikuLibraryToolGroup(
                        title = stringResource(KMR.strings.library_tools_tidy),
                        tools = listOf(
                            EggikuLibraryTool(
                                Icons.AutoMirrored.Outlined.Sort,
                                stringResource(KMR.strings.library_tools_quick_sort),
                                stringResource(KMR.strings.library_tools_quick_sort_sub),
                            ) { navigator?.push(EggikuQuickSortScreen()) },
                            EggikuLibraryTool(
                                Icons.Outlined.AutoFixHigh,
                                stringResource(KMR.strings.library_tools_smart),
                                stringResource(KMR.strings.library_tools_smart_sub),
                            ) { navigator?.push(EggikuSmartRulesScreen()) },
                            EggikuLibraryTool(
                                Icons.Outlined.ContentCopy,
                                stringResource(KMR.strings.library_tools_duplicates),
                                stringResource(KMR.strings.library_tools_duplicates_sub),
                            ) { navigator?.push(EggikuDuplicatesScreen()) },
                            EggikuLibraryTool(
                                Icons.Outlined.HourglassBottom,
                                stringResource(KMR.strings.eggiku_dead_series),
                                stringResource(KMR.strings.library_tools_dead_sub),
                            ) { navigator?.push(EggikuDeadSeriesScreen()) },
                        ),
                    ),
                    EggikuLibraryToolGroup(
                        title = stringResource(KMR.strings.library_tools_fix),
                        list = true,
                        tools = listOf(
                            EggikuLibraryTool(Icons.AutoMirrored.Outlined.Undo, stringResource(KMR.strings.migration_undo)) {
                                scope.launch {
                                    val count = EggikuMigrationUndo.undoLast()
                                    context.toast(
                                        if (count == 0) {
                                            context.stringResource(KMR.strings.migration_undo_none)
                                        } else {
                                            context.stringResource(KMR.strings.migration_undone, count)
                                        },
                                    )
                                }
                            },
                            EggikuLibraryTool(Icons.Outlined.Storage, stringResource(MR.strings.pref_invalidate_download_cache)) {
                                onInvalidateDownloadCache(context)
                            },
                        ),
                    ),
                ),
            )
            // KMK <--
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun LibrarySelectionToolbar(
    selectedCount: Int,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    // KMK -->
    onClickSelectByRule: (() -> Unit)?,
    onClickBulkEdit: (() -> Unit)?,
    // KMK <--
) {
    AppBar(
        titleContent = { Text(text = "$selectedCount") },
        actions = {
            AppBarActions(
                // KMK -->
                persistentListOf<AppBar.AppBarAction>(
                    // KMK <--
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = Icons.Outlined.SelectAll,
                        onClick = onClickSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = Icons.Outlined.FlipToBack,
                        onClick = onClickInvertSelection,
                    ),
                ).builder().apply {
                    // KMK -->
                    if (onClickSelectByRule != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(KMR.strings.bulk_select_by_rule),
                                onClick = onClickSelectByRule,
                            ),
                        )
                    }
                    if (onClickBulkEdit != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(KMR.strings.bulk_edit),
                                onClick = onClickBulkEdit,
                            ),
                        )
                    }
                    // KMK <--
                }.build(),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClickUnselectAll,
    )
}

@Immutable
data class LibraryToolbarTitle(
    val text: String,
    val numberOfManga: Int? = null,
)

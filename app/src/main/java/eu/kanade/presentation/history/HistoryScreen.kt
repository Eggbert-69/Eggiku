package eu.kanade.presentation.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.history.components.EggikuHistoryCoverTile
import eu.kanade.presentation.history.components.EggikuHistoryDropdown
import eu.kanade.presentation.history.components.EggikuInkDayHeader
import eu.kanade.presentation.history.components.EggikuThisWeekCard
import eu.kanade.presentation.history.components.EggikuTimelineTime
import eu.kanade.presentation.history.components.HistoryItem
import eu.kanade.presentation.history.components.eggikuReadTime
import eu.kanade.presentation.manga.components.rememberEggikuSeriesReadTimes
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.animateItemFastScroll
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.history.HistoryScreenModel
import eu.kanade.tachiyomi.ui.history.HistoryScreenModel.HistorySelectionOptions
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.util.lang.toLocalDate
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.components.material.EggikuHairline
import tachiyomi.presentation.core.components.material.EggikuLayout
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.eggikuLayout
import tachiyomi.presentation.core.components.material.eggikuListCard
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.plus
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun HistoryScreen(
    state: HistoryScreenModel.State,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String?) -> Unit,
    onClickCover: (mangaId: Long) -> Unit,
    onClickResume: (mangaId: Long, chapterId: Long) -> Unit,
    onClickFavorite: (mangaId: Long) -> Unit,
    onDialogChange: (HistoryScreenModel.Dialog?) -> Unit,
    // KMK -->
    toggleSelectionMode: () -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,
    onHistorySelected: (HistoryWithRelations, HistorySelectionOptions) -> Unit,
    onFilterClicked: () -> Unit,
    hasActiveFilters: Boolean,
    usePanoramaCover: Boolean,
    // KMK <--
) {
    // KMK -->
    BackHandler(enabled = state.selectionMode, onBack = toggleSelectionMode)
    // KMK <--

    Scaffold(
        topBar = { scrollBehavior ->
            // KMK -->
            when {
                state.selectionMode -> HistorySelectionToolbar(
                    selectedCount = state.selection.size,
                    onCancelActionMode = toggleSelectionMode,
                    onClickSelectAll = { onSelectAll(true) },
                    onClickInvertSelection = onInvertSelection,
                    onClickClearHistory = { onDialogChange(HistoryScreenModel.Dialog.Delete(state.selected)) },
                )
                // KMK <--
                else -> SearchToolbar(
                    titleContent = { AppBarTitle(stringResource(MR.strings.history)) },
                    searchQuery = state.searchQuery,
                    onChangeSearchQuery = onSearchQueryChange,
                    actions = {
                        AppBarActions(
                            persistentListOf(
                                // KMK -->
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_filter),
                                    icon = Icons.Outlined.FilterList,
                                    iconTint = if (hasActiveFilters) MaterialTheme.colorScheme.active else LocalContentColor.current,
                                    onClick = onFilterClicked,
                                ),
                                // KMK <--
                                AppBar.Action(
                                    title = stringResource(MR.strings.pref_clear_history),
                                    // KMK -->
                                    icon = Icons.Outlined.Checklist,
                                    onClick = toggleSelectionMode,
                                    // KMK <--
                                ),
                            ),
                        )
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        state.list.let {
            // KMK -->
            if (state.isLoading) {
                // KMK <--
                LoadingScreen(Modifier.padding(contentPadding))
            } else if (it.isEmpty()) {
                val msg = if (!state.searchQuery.isNullOrEmpty()) {
                    MR.strings.no_results_found
                } else {
                    MR.strings.information_no_recent_manga
                }
                EmptyScreen(
                    stringRes = msg,
                    modifier = Modifier.padding(contentPadding),
                )
            } else {
                // KMK -->
                val uiModels = remember(state.list) { state.getUiModel() }
                // KMK <--
                HistoryScreenContent(
                    // KMK -->
                    state = state,
                    history = uiModels,
                    // KMK <--
                    contentPadding = contentPadding,
                    onClickCover = { history -> onClickCover(history.mangaId) },
                    onClickResume = { history -> onClickResume(history.mangaId, history.chapterId) },
                    onClickDelete = { item -> onDialogChange(HistoryScreenModel.Dialog.Delete(item)) },
                    onClickFavorite = { history -> onClickFavorite(history.mangaId) },
                    // KMK -->
                    selectionMode = state.selectionMode,
                    onHistorySelected = onHistorySelected,
                    usePanoramaCover = usePanoramaCover,
                    // KMK <--
                )
            }
        }
    }
}

@Composable
private fun HistoryScreenContent(
    // KMK -->
    state: HistoryScreenModel.State,

    history: List<HistoryUiModel>,
    contentPadding: PaddingValues,
    onClickCover: (HistoryWithRelations) -> Unit,
    onClickResume: (HistoryWithRelations) -> Unit,
    onClickDelete: (HistoryWithRelations) -> Unit,
    onClickFavorite: (HistoryWithRelations) -> Unit,
    // KMK -->
    selectionMode: Boolean,
    onHistorySelected: (HistoryWithRelations, HistorySelectionOptions) -> Unit,
    usePanoramaCover: Boolean,
    // KMK <--
) {
    // KMK -->
    val seriesReadTimes = rememberEggikuSeriesReadTimes(history)
    val readTimeContext = LocalContext.current
    val layout = eggikuLayout
    val seriesReadTime: (HistoryWithRelations) -> String? = { value ->
        seriesReadTimes[value.mangaId]
            ?.takeIf { it >= 1_000 }
            ?.milliseconds
            ?.toDurationString(readTimeContext, "")
    }
    val select: (HistoryWithRelations, Boolean, Boolean) -> Unit = { value, isSelected, fromLongPress ->
        onHistorySelected(
            value,
            HistorySelectionOptions(
                selected = !isSelected,
                fromLongPress = fromLongPress,
            ),
        )
    }
    // Gallery GUI: History is a wall of covers, grouped by day
    if (layout == EggikuLayout.GALLERY) {
        FastScrollLazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            contentPadding = contentPadding + PaddingValues(horizontal = 8.dp),
        ) {
            items(
                items = history,
                key = { "history-${it.hashCode()}" },
                span = { item ->
                    when (item) {
                        is HistoryUiModel.Header -> GridItemSpan(maxLineSpan)
                        is HistoryUiModel.Item -> GridItemSpan(1)
                    }
                },
                contentType = {
                    when (it) {
                        is HistoryUiModel.Header -> "header"
                        is HistoryUiModel.Item -> "item"
                    }
                },
            ) { item ->
                when (item) {
                    is HistoryUiModel.Header -> EggikuHistoryDayHeader(
                        day = relativeDateText(item.date),
                        totals = eggikuDayTotals(state, item.date),
                    )
                    is HistoryUiModel.Item -> {
                        val value = item.item
                        val isSelected = remember(state.selection) { value.chapterId in state.selection }
                        EggikuHistoryCoverTile(
                            history = value,
                            readTime = seriesReadTime(value),
                            selected = isSelected,
                            onClick = {
                                if (selectionMode) select(value, isSelected, false) else onClickResume(value)
                            },
                            onLongClick = { select(value, isSelected, true) },
                            onClickFavorite = { onClickFavorite(value) },
                        )
                    }
                }
            }
        }
        return
    }
    // KMK <--
    FastScrollLazyColumn(
        contentPadding = contentPadding,
    ) {
        // KMK -->
        // Islands GUIs: the week so far sits above the list
        if (layout == EggikuLayout.ISLANDS) {
            item(key = "eggiku-this-week", contentType = "week") {
                EggikuThisWeekCard(byDay = state.eggikuReads.byDay)
            }
        }
        // KMK <--
        // KMK -->
        itemsIndexed(
            // KMK <--
            items = history,
            key = { _, it -> "history-${it.hashCode()}" },
            contentType = { _, it ->
                when (it) {
                    is HistoryUiModel.Header -> "header"
                    is HistoryUiModel.Item -> "item"
                }
            },
        ) { index, item ->
            when (item) {
                is HistoryUiModel.Header -> {
                    // KMK -->
                    // The day's totals: "Today · 14 chapters · 1h 20m"
                    val totalText = eggikuDayTotals(state, item.date)
                    if (layout.isInk) {
                        // Ink GUIs: a serif day heading over a hairline
                        EggikuInkDayHeader(
                            day = relativeDateText(item.date),
                            totals = totalText,
                            modifier = Modifier.animateItemFastScroll(),
                        )
                    } else {
                        // A big day heading with the day's totals in a small pill
                        EggikuHistoryDayHeader(
                            day = relativeDateText(item.date),
                            totals = totalText,
                            modifier = Modifier.animateItemFastScroll(),
                        )
                    }
                    // KMK <--
                }
                is HistoryUiModel.Item -> {
                    val value = item.item
                    // KMK -->
                    val isSelected = remember(state.selection) { value.chapterId in state.selection }
                    // KMK <--
                    // KMK -->
                    // The entry plus its "6 chapters · 48m" dropdown
                    val entry: @Composable () -> Unit = {
                        // KMK <--
                        HistoryItem(
                            history = value,
                            onClickCover = { onClickCover(value) },
                            // KMK -->
                            onClick = {
                                when {
                                    selectionMode -> select(value, isSelected, false)
                                    else -> onClickResume(value)
                                }
                            },
                            onLongClick = { select(value, isSelected, true) },
                            // KMK <--
                            onClickDelete = { onClickDelete(value) },
                            onClickFavorite = { onClickFavorite(value) },
                            // KMK -->
                            selected = isSelected,
                            readProgress = value.lastPageRead
                                .takeIf { !value.read && it > 0L }
                                ?.let {
                                    stringResource(
                                        MR.strings.chapter_progress,
                                        it + 1,
                                    )
                                },
                            hasUnread = value.unreadCount > 0,
                            usePanoramaCover = usePanoramaCover,
                            seriesReadTime = seriesReadTime(value),
                            // KMK <--
                        )
                        // KMK -->
                        val entryDay = value.readAt?.time?.toLocalDate()
                        if (entryDay != null && !selectionMode) {
                            EggikuHistoryDropdown(
                                lines = state.eggikuReads.bySeries[value.mangaId].orEmpty(),
                                day = entryDay,
                                onOpenChapter = { chapterId ->
                                    readTimeContext.startActivity(
                                        ReaderActivity.newIntent(readTimeContext, value.mangaId, chapterId),
                                    )
                                },
                            )
                        }
                    }
                    when (layout) {
                        // Ink GUIs: a timeline, with the time read down the side
                        EggikuLayout.INK, EggikuLayout.INK_GLASS -> {
                            val rowModifier = if (layout == EggikuLayout.INK_GLASS) {
                                Modifier.animateItemFastScroll().eggikuListCard()
                            } else {
                                Modifier.animateItemFastScroll()
                            }
                            Column(modifier = rowModifier) {
                                Row {
                                    EggikuTimelineTime(
                                        time = eggikuReadTime(value),
                                        modifier = Modifier.width(64.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        entry()
                                    }
                                }
                                if (layout == EggikuLayout.INK) {
                                    EggikuHairline(modifier = Modifier.padding(start = 76.dp, end = 16.dp))
                                }
                            }
                        }
                        // Aurora GUIs: each day's entries share one frosted panel
                        EggikuLayout.AURORA -> {
                            val first = history.getOrNull(index - 1) !is HistoryUiModel.Item
                            val last = history.getOrNull(index + 1) !is HistoryUiModel.Item
                            val corner = LocalEggikuCorners.current.card + 4.dp
                            val shape = RoundedCornerShape(
                                topStart = if (first) corner else 0.dp,
                                topEnd = if (first) corner else 0.dp,
                                bottomStart = if (last) corner else 0.dp,
                                bottomEnd = if (last) corner else 0.dp,
                            )
                            Column(
                                modifier = Modifier
                                    .animateItemFastScroll()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = if (last) 8.dp else 0.dp)
                                    .glass(shape = shape, outlined = false),
                            ) {
                                entry()
                                if (!last) {
                                    EggikuHairline(modifier = Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                        // The entry plus its dropdown share one card
                        else -> Column(modifier = Modifier.animateItemFastScroll().eggikuListCard()) {
                            entry()
                        }
                    }
                    // KMK <--
                }
            }
        }
    }
}

// KMK -->
@Composable
private fun eggikuDayTotals(state: HistoryScreenModel.State, date: LocalDate): String? {
    val context = LocalContext.current
    val total = state.eggikuReads.byDay[date] ?: return null
    val chapters = pluralStringResource(KMR.plurals.history_chapters_that_day, total.chapters, total.chapters)
    val time = if (total.timeMs >= 1_000) {
        " · " + total.timeMs.milliseconds.toDurationString(context, "")
    } else {
        ""
    }
    return "$chapters$time"
}
// KMK <--

sealed interface HistoryUiModel {
    data class Header(val date: LocalDate) : HistoryUiModel
    // KMK -->
    data class Item(val item: HistoryWithRelations) : HistoryUiModel
    // KMK <--
}

// KMK -->
@Composable
private fun HistorySelectionToolbar(
    selectedCount: Int,
    onCancelActionMode: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    onClickClearHistory: () -> Unit,
) {
    AppBar(
        titleContent = { Text(text = "$selectedCount") },
        actions = {
            AppBarActions(
                persistentListOf(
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
                    AppBar.Action(
                        title = stringResource(MR.strings.pref_clear_history),
                        icon = Icons.Outlined.DeleteSweep,
                        onClick = onClickClearHistory,
                        enabled = selectedCount > 0,
                    ),
                ),
            )
        },
        isActionMode = true,
        onCancelActionMode = onCancelActionMode,
    )
}
// KMK <--

@PreviewLightDark
@Composable
internal fun HistoryScreenPreviews(
    @PreviewParameter(HistoryScreenModelStateProvider::class)
    historyState: HistoryScreenModel.State,
) {
    TachiyomiPreviewTheme {
        HistoryScreen(
            state = historyState,
            snackbarHostState = SnackbarHostState(),
            onSearchQueryChange = {},
            onClickCover = {},
            onClickResume = { _, _ -> run {} },
            onDialogChange = {},
            onClickFavorite = {},
            // KMK -->
            toggleSelectionMode = {},
            onSelectAll = {},
            onInvertSelection = {},
            onHistorySelected = { _, _ -> },
            onFilterClicked = {},
            hasActiveFilters = true,
            usePanoramaCover = true,
            // KMK <--
        )
    }
}

// KMK -->
@Composable
private fun EggikuHistoryDayHeader(day: String, totals: String?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = day,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        totals?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
// KMK <--

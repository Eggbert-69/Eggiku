package eu.kanade.presentation.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import eu.kanade.presentation.history.components.AuroraJumpBackIn
import eu.kanade.presentation.history.components.AuroraWeekRing
import eu.kanade.presentation.history.components.EggikuHistoryDropdown
import eu.kanade.presentation.history.components.EggikuWeek
import eu.kanade.presentation.history.components.HistoryItem
import eu.kanade.presentation.history.components.InkDayHeader
import eu.kanade.presentation.history.components.InkHistoryRow
import eu.kanade.presentation.history.components.InkWeekQuote
import eu.kanade.presentation.history.components.IslandsWeekCard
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
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.eggikuListCard
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.theme.active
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
    val gui = eggikuGui
    val week = remember(state.eggikuReads) { EggikuWeek.of(state.eggikuReads.byDay) }
    // KMK <--
    FastScrollLazyColumn(
        contentPadding = contentPadding,
    ) {
        // KMK -->
        // Each GUI opens History with this week: a card, a pull quote or a ring
        if (gui != EggikuGui.CUSTOM && !selectionMode) {
            item(key = "gui-week", contentType = "gui-week") {
                when (gui) {
                    EggikuGui.FLOATING_ISLANDS -> IslandsWeekCard(week)
                    EggikuGui.MIDNIGHT_INK -> InkWeekQuote(week)
                    EggikuGui.AURORA -> Column {
                        AuroraWeekRing(week)
                        AuroraJumpBackIn(
                            entries = remember(history) {
                                history.filterIsInstance<HistoryUiModel.Item>()
                                    .map { it.item }
                                    .distinctBy { it.mangaId }
                                    .take(8)
                            },
                            onResume = onClickResume,
                        )
                    }
                    EggikuGui.CUSTOM -> Unit
                }
            }
        }
        // KMK <--
        items(
            items = history,
            key = { "history-${it.hashCode()}" },
            contentType = {
                when (it) {
                    is HistoryUiModel.Header -> "header"
                    is HistoryUiModel.Item -> "item"
                }
            },
        ) { item ->
            when (item) {
                is HistoryUiModel.Header -> {
                    // KMK -->
                    // The day's totals: "Today · 14 chapters · 1h 20m"
                    val total = state.eggikuReads.byDay[item.date]
                    val totalText = total?.let {
                        val chapters = pluralStringResource(KMR.plurals.history_chapters_that_day, it.chapters, it.chapters)
                        val time = if (it.timeMs >= 1_000) {
                            " · " + it.timeMs.milliseconds.toDurationString(readTimeContext, "")
                        } else {
                            ""
                        }
                        "$chapters$time"
                    }
                    // A big day heading with the day's totals in a small pill; Midnight Ink: serif on a rule
                    if (gui == EggikuGui.MIDNIGHT_INK) {
                        InkDayHeader(
                            day = relativeDateText(item.date),
                            totals = totalText,
                            modifier = Modifier.animateItemFastScroll(),
                        )
                    } else {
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
                    // Midnight Ink: the time in the margin and the title in serif, no cover
                    if (gui == EggikuGui.MIDNIGHT_INK) {
                        InkHistoryRow(
                            history = value,
                            selected = isSelected,
                            readTime = seriesReadTimes[value.mangaId]
                                ?.takeIf { it >= 1_000 }
                                ?.milliseconds
                                ?.toDurationString(readTimeContext, ""),
                            onClick = {
                                if (selectionMode) {
                                    onHistorySelected(value, HistorySelectionOptions(!isSelected, fromLongPress = false))
                                } else {
                                    onClickResume(value)
                                }
                            },
                            onLongClick = {
                                onHistorySelected(value, HistorySelectionOptions(!isSelected, fromLongPress = true))
                            },
                            onClickDelete = { onClickDelete(value) },
                            modifier = Modifier.animateItemFastScroll(),
                        )
                        return@items
                    }
                    // KMK <--
                    // KMK -->
                    // The entry plus its "6 chapters · 48m" dropdown share one card
                    Column(modifier = Modifier.animateItemFastScroll().eggikuListCard()) {
                        // KMK <--
                        HistoryItem(
                            history = value,
                            onClickCover = { onClickCover(value) },
                            // KMK -->
                            onClick = {
                                when {
                                    selectionMode -> onHistorySelected(
                                        item.item,
                                        HistorySelectionOptions(
                                            selected = !isSelected,
                                            fromLongPress = false,
                                        ),
                                    )
                                    else -> onClickResume(value)
                                }
                            },
                            onLongClick = {
                                onHistorySelected(
                                    item.item,
                                    HistorySelectionOptions(
                                        selected = !isSelected,
                                        fromLongPress = true,
                                    ),
                                )
                            },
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
                            seriesReadTime = seriesReadTimes[value.mangaId]
                                ?.takeIf { it >= 1_000 }
                                ?.milliseconds
                                ?.toDurationString(readTimeContext, ""),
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
                    // KMK <--
                }
            }
        }
    }
}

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

package eu.kanade.presentation.updates

// KMK -->
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.EggikuSpoilerShield
import eu.kanade.presentation.components.EggikuSpoilerText
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterDownloadIndicator
import eu.kanade.presentation.manga.components.DotSeparatorText
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.manga.components.MangaCoverHide
import eu.kanade.presentation.manga.components.RatioSwitchToPanorama
import eu.kanade.presentation.manga.components.getSwipeAction
import eu.kanade.presentation.manga.components.swipeActionThreshold
import eu.kanade.presentation.util.animateItemFastScroll
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.updates.UpdatesItem
import eu.kanade.tachiyomi.ui.updates.UpdatesScreenModel.UpdateSelectionOptions
import eu.kanade.tachiyomi.ui.updates.groupByDateAndManga
import eu.kanade.tachiyomi.util.lang.toLocalDate
import exh.debug.DebugToggles
import me.saket.swipe.SwipeableActionsBox
import mihon.feature.upcoming.DateHeading
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.eggikuGuiRow
import tachiyomi.presentation.core.components.material.eggikuListCard
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.selectedBackground
import java.time.LocalDate
// KMK <--

internal fun LazyListScope.updatesLastUpdatedItem(
    lastUpdated: Long,
) {
    item(key = "updates-lastUpdated") {
        Box(
            modifier = Modifier
                .animateItemFastScroll()
                .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        ) {
            Text(
                text = stringResource(MR.strings.updates_last_update_info, relativeTimeSpanString(lastUpdated)),
                fontStyle = FontStyle.Italic,
            )
        }
    }
}

internal fun LazyListScope.updatesUiItems(
    uiModels: List<UpdatesUiModel>,
    // KMK -->
    expandedState: Set<String>,
    styledToday: LocalDate?,
    collapseToggle: (key: String) -> Unit,
    usePanoramaCover: Boolean,
    // KMK <--
    selectionMode: Boolean,
    // SY -->
    preserveReadingPosition: Boolean,
    // SY <--
    onUpdateSelected: (UpdatesItem, /* KMK --> */ UpdateSelectionOptions /* KMK <-- */) -> Unit,
    onClickCover: (UpdatesItem) -> Unit,
    onClickUpdate: (UpdatesItem) -> Unit,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    // KMK -->
    updateSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    updateSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    onUpdateSwipe: (UpdatesItem, LibraryPreferences.ChapterSwipeAction) -> Unit,
    // KMK <--
) {
    // KMK -->
    // Where each shown row sits in its day, so a GUI can join a day's rows into one panel
    fun UpdatesWithRelations.isEarlier() = styledToday != null && dateFetch.toLocalDate() < styledToday
    fun UpdatesWithRelations.groupKey() = if (isEarlier()) "earlier-$mangaId" else groupByDateAndManga()
    val counts = if (styledToday != null) {
        uiModels.filterIsInstance<UpdatesUiModel.Item>().groupingBy { it.item.update.groupKey() }.eachCount()
    } else {
        emptyMap()
    }
    // A collapsed group counts as unread if any chapter in it is, not just the one on top
    val unreadGroups = if (styledToday != null) {
        uiModels.filterIsInstance<UpdatesUiModel.Item>()
            .filterNot { it.item.update.read }
            .mapTo(HashSet()) { it.item.update.groupKey() }
    } else {
        emptySet()
    }
    val rowPlace = HashMap<UpdatesUiModel, Pair<Int, Int>>()
    run {
        var group = mutableListOf<UpdatesUiModel>()
        fun flush() {
            group.forEachIndexed { i, m -> rowPlace[m] = i to group.size }
            group = mutableListOf()
        }
        uiModels.forEach { m ->
            when (m) {
                is UpdatesUiModel.Header, UpdatesUiModel.Earlier -> flush()
                is UpdatesUiModel.Item -> {
                    val shown = m is UpdatesUiModel.Leader ||
                        expandedState.contains(m.item.update.groupKey())
                    if (shown) group.add(m)
                }
            }
        }
        flush()
    }
    // KMK <--
    items(
        items = uiModels,
        contentType = {
            when (it) {
                is UpdatesUiModel.Header, UpdatesUiModel.Earlier -> "header"
                is UpdatesUiModel.Item -> "item"
            }
        },
        key = {
            when (it) {
                is UpdatesUiModel.Header -> "updatesHeader-${it.hashCode()}"
                UpdatesUiModel.Earlier -> "updates-earlier"
                is UpdatesUiModel.Item -> "updates-${it.item.update.mangaId}-${it.item.update.chapterId}"
            }
        },
    ) { item ->
        when (item) {
            // KMK -->
            UpdatesUiModel.Earlier -> Text(
                text = stringResource(KMR.strings.gui_updates_earlier),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            // KMK <--
            is UpdatesUiModel.Header -> {
                // KMK -->
                DateHeading(
                    modifier = Modifier.animateItemFastScroll()
                        .padding(top = MaterialTheme.padding.extraSmall),
                    date = item.date,
                    mangaCount = item.mangaCount,
                )
                // KMK <--
            }
            is UpdatesUiModel.Item -> {
                val updatesItem = item.item
                // KMK -->
                val isLeader = item is UpdatesUiModel.Leader
                val groupKey = updatesItem.update.groupKey()
                val isExpanded = groupKey in expandedState
                val groupCount = counts[groupKey] ?: 1
                val collapsedGroup = isLeader && !isExpanded && groupCount > 1
                val earlierThan = styledToday.takeIf { updatesItem.update.isEarlier() }

                AnimatedVisibility(
                    visible = isLeader || isExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    // KMK <--
                    UpdatesUiItem(
                        modifier = Modifier.animateItemFastScroll().let { m ->
                            val (index, count) = rowPlace[item] ?: (0 to 1)
                            // KMK -->
                            if (styledToday != null) {
                                m.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)
                                    .glassLite(RoundedCornerShape(LocalEggikuCorners.current.card))
                            } else {
                                m.eggikuGuiRow(index, count) { eggikuListCard() }
                            }
                            // KMK <--
                        },
                        update = updatesItem.update,
                        selected = updatesItem.selected,
                        readProgress = updatesItem.update.lastPageRead
                            .takeIf {
                                /* SY --> */(
                                    !updatesItem.update.read ||
                                        (preserveReadingPosition && updatesItem.isEhBasedUpdate())
                                    )/* SY <-- */ &&
                                    it > 0L
                            }
                            ?.let {
                                stringResource(
                                    MR.strings.chapter_progress,
                                    it + 1,
                                )
                            },
                        onLongClick = {
                            onUpdateSelected(
                                updatesItem,
                                // KMK -->
                                UpdateSelectionOptions(
                                    selected = !updatesItem.selected,
                                    fromLongPress = true,
                                    isGroup = isLeader && item.isExpandable,
                                    isExpanded = isExpanded,
                                    earlierThan = earlierThan,
                                ),
                                // KMK <--
                            )
                        },
                        onClick = {
                            when {
                                selectionMode -> onUpdateSelected(
                                    updatesItem,
                                    // KMK -->
                                    UpdateSelectionOptions(
                                        selected = !updatesItem.selected,
                                        fromLongPress = false,
                                        isGroup = isLeader && item.isExpandable,
                                        isExpanded = isExpanded,
                                        earlierThan = earlierThan,
                                    ),
                                    // KMK <--
                                )
                                // KMK -->
                                collapsedGroup -> collapseToggle(groupKey)
                                // KMK <--
                                else -> onClickUpdate(updatesItem)
                            }
                        },
                        onClickCover = { onClickCover(updatesItem) }.takeIf { !selectionMode },
                        onDownloadChapter = { action: ChapterDownloadAction ->
                            onDownloadChapter(listOf(updatesItem), action)
                        }.takeIf { !selectionMode },
                        downloadStateProvider = updatesItem.downloadStateProvider,
                        downloadProgressProvider = updatesItem.downloadProgressProvider,
                        // KMK -->
                        updateSwipeStartAction = updateSwipeStartAction,
                        updateSwipeEndAction = updateSwipeEndAction,
                        onUpdateSwipe = {
                            onUpdateSwipe(updatesItem, it)
                        },
                        isLeader = isLeader,
                        isExpandable = item.isExpandable,
                        expanded = isExpanded,
                        collapseToggle = { collapseToggle(groupKey) },
                        collapsedCount = groupCount.takeIf { collapsedGroup },
                        collapsedUnread = collapsedGroup && groupKey in unreadGroups,
                        usePanoramaCover = usePanoramaCover,
                        // KMK <--
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdatesUiItem(
    update: UpdatesWithRelations,
    selected: Boolean,
    readProgress: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickCover: (() -> Unit)?,
    onDownloadChapter: ((ChapterDownloadAction) -> Unit)?,
    // Download Indicator
    downloadStateProvider: () -> Download.State,
    downloadProgressProvider: () -> Int,
    // KMK -->
    updateSwipeStartAction: LibraryPreferences.ChapterSwipeAction,
    updateSwipeEndAction: LibraryPreferences.ChapterSwipeAction,
    onUpdateSwipe: (LibraryPreferences.ChapterSwipeAction) -> Unit,
    isLeader: Boolean,
    isExpandable: Boolean,
    expanded: Boolean,
    collapseToggle: () -> Unit,
    collapsedCount: Int?,
    collapsedUnread: Boolean,
    usePanoramaCover: Boolean,
    // KMK <--
    modifier: Modifier = Modifier,
    // KMK -->
    coverRatio: MutableFloatState = remember { mutableFloatStateOf(1f) },
    // KMK <--
) {
    val haptic = LocalHapticFeedback.current
    // KMK -->
    val textAlpha = if (update.read && !collapsedUnread) DISABLED_ALPHA else 1f
    // KMK <--

    // KMK -->
    val swipeBackground = MaterialTheme.colorScheme.primaryContainer
    val swipeStart = remember(updateSwipeStartAction, update.read, update.bookmark, downloadStateProvider()) {
        getSwipeAction(
            action = updateSwipeStartAction,
            read = update.read,
            bookmark = update.bookmark,
            downloadState = downloadStateProvider(),
            background = swipeBackground,
            onSwipe = { onUpdateSwipe(updateSwipeStartAction) },
        )
    }
    val swipeEnd = remember(updateSwipeEndAction, update.read, update.bookmark, downloadStateProvider()) {
        getSwipeAction(
            action = updateSwipeEndAction,
            read = update.read,
            bookmark = update.bookmark,
            downloadState = downloadStateProvider(),
            background = swipeBackground,
            onSwipe = { onUpdateSwipe(updateSwipeEndAction) },
        )
    }

    SwipeableActionsBox(
        modifier = modifier.clipToBounds(),
        startActions = listOfNotNull(swipeStart),
        endActions = listOfNotNull(swipeEnd),
        swipeThreshold = swipeActionThreshold,
        backgroundUntilSwipeThreshold = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        // KMK <--
        Row(
            modifier = Modifier
                .selectedBackground(selected)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    },
                )
                .padding(top = if (isLeader) MaterialTheme.padding.small else 0.dp)
                .padding(
                    // KMK -->
                    vertical = if (isLeader) MaterialTheme.padding.extraSmall else 0.dp,
                    // KMK <--
                    horizontal = MaterialTheme.padding.medium,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // KMK -->
            val mangaCover = update.coverData
            val coverIsWide = coverRatio.floatValue <= RatioSwitchToPanorama
            val bgColor = mangaCover.dominantCoverColors?.first?.let { Color(it) }
            val onBgColor = mangaCover.dominantCoverColors?.second
            if (isLeader) {
                if (DebugToggles.HIDE_COVER_IMAGE_ONLY_SHOW_COLOR.enabled) {
                    MangaCoverHide.Book(
                        modifier = Modifier
                            .width(UpdateItemWidth),
                        bgColor = bgColor ?: MaterialTheme.colorScheme.surface.takeIf { selected },
                        tint = onBgColor,
                        size = MangaCover.Size.Medium,
                    )
                } else {
                    if (usePanoramaCover && coverIsWide) {
                        MangaCover.Panorama(
                            modifier = Modifier
                                .width(UpdateItemPanoramaWidth),
                            data = mangaCover,
                            onClick = onClickCover,
                            // KMK -->
                            bgColor = bgColor,
                            tint = onBgColor,
                            size = MangaCover.Size.Medium,
                            onCoverLoaded = { _, result ->
                                val image = result.result.image
                                coverRatio.floatValue = image.height.toFloat() / image.width
                            },
                            // KMK <--
                        )
                    } else {
                        // KMK <--
                        MangaCover.Book(
                            modifier = Modifier
                                // KMK -->
                                .width(UpdateItemWidth),
                            // KMK <--
                            data = mangaCover,
                            onClick = onClickCover,
                            // KMK -->
                            bgColor = bgColor,
                            tint = onBgColor,
                            size = MangaCover.Size.Medium,
                            onCoverLoaded = { _, result ->
                                val image = result.result.image
                                coverRatio.floatValue = image.height.toFloat() / image.width
                            },
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(if (usePanoramaCover && coverIsWide) UpdateItemPanoramaWidth else UpdateItemWidth),
                )
                // KMK <--
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = MaterialTheme.padding.medium)
                    .weight(1f),
            ) {
                // KMK -->
                if (isLeader) {
                    // KMK <--
                    Text(
                        text = update.mangaTitle,
                        maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalContentColor.current.copy(alpha = textAlpha),
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // KMK -->
                if (collapsedCount != null) {
                    Text(
                        text = stringResource(KMR.strings.gui_updates_chapter_count, collapsedCount),
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    // KMK <--
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var textHeight by remember { mutableIntStateOf(0) }
                        if (!update.read) {
                            Icon(
                                imageVector = Icons.Filled.Circle,
                                contentDescription = stringResource(MR.strings.unread),
                                modifier = Modifier
                                    .height(8.dp)
                                    .padding(end = 4.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (update.bookmark) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                                modifier = Modifier
                                    .sizeIn(maxHeight = with(LocalDensity.current) { textHeight.toDp() - 2.dp }),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        // KMK -->
                        val spoilerShield by remember { EggikuSpoilerShield.pref() }.collectAsState()
                        EggikuSpoilerText(
                            text = update.chapterName,
                            shielded = spoilerShield && !update.read,
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalContentColor.current.copy(alpha = textAlpha),
                            onTextLayout = { textHeight = it.size.height },
                            modifier = Modifier
                                .weight(weight = 1f, fill = false),
                        )
                        // KMK <--
                        if (readProgress != null) {
                            DotSeparatorText()
                            Text(
                                text = readProgress,
                                maxLines = 1,
                                color = LocalContentColor.current.copy(alpha = DISABLED_ALPHA),
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    // KMK -->
                }
                // KMK <--
            }

            // KMK -->
            if (isLeader && isExpandable) {
                CollapseButton(
                    expanded = expanded,
                    collapseToggle = collapseToggle,
                )
            }
            // KMK <--

            ChapterDownloadIndicator(
                enabled = onDownloadChapter != null,
                modifier = Modifier.padding(start = 4.dp),
                downloadStateProvider = downloadStateProvider,
                downloadProgressProvider = downloadProgressProvider,
                onClick = { onDownloadChapter?.invoke(it) },
            )
        }
    }
}

// KMK -->
@Composable
fun CollapseButton(
    expanded: Boolean,
    collapseToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val painter = rememberAnimatedVectorPainter(
        AnimatedImageVector.animatedVectorResource(R.drawable.anim_caret_down),
        !expanded,
    )

    Box(
        modifier = modifier
            .size(IndicatorSize + MaterialTheme.padding.extraSmall),
        contentAlignment = Alignment.TopCenter,
    ) {
        IconButton(
            onClick = { collapseToggle() },
            modifier = Modifier.size(IndicatorSize),
        ) {
            Icon(
                painter = painter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private val IndicatorSize = MaterialTheme.padding.large

private val UpdateItemPanoramaWidth = 108.dp // Book cover
private val UpdateItemWidth = 48.dp
// KMK <--

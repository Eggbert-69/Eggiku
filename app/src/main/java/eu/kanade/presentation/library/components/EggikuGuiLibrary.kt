package eu.kanade.presentation.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import eu.kanade.tachiyomi.ui.library.LibraryItem
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuHairline
import tachiyomi.presentation.core.components.material.EggikuLayout
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.eggikuInkLabel
import tachiyomi.presentation.core.components.material.eggikuListCard
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.selectedBackground
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel

// KMK -->

/**
 * The big title at the top of the Library. Islands: "Library" with a greeting for the time of day.
 * Ink: a huge serif "Library" with today's date. Other GUIs have none.
 */
@Composable
internal fun EggikuLibraryHeader(layout: EggikuLayout, modifier: Modifier = Modifier) {
    when (layout) {
        EggikuLayout.ISLANDS -> {
            val greeting = when (LocalTime.now().hour) {
                in 5..11 -> KMR.strings.gui_greeting_morning
                in 12..16 -> KMR.strings.gui_greeting_afternoon
                in 17..21 -> KMR.strings.gui_greeting_evening
                else -> KMR.strings.gui_greeting_night
            }
            Column(modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp)) {
                Text(
                    text = stringResource(greeting),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(MR.strings.label_library),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        EggikuLayout.INK, EggikuLayout.INK_GLASS -> {
            val date = remember {
                LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))
                    .uppercase(Locale.getDefault())
            }
            Column(modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 6.dp)) {
                Text(
                    text = date,
                    style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    // displayMedium is serif in the Ink GUIs
                    text = stringResource(MR.strings.label_library),
                    style = MaterialTheme.typography.displayMedium,
                )
            }
        }
        else -> Unit
    }
}

/** Midnight Ink and Ink Glass: category names as spaced capitals, underlined when picked, on a thin line */
@Composable
internal fun EggikuInkCategoryTabs(
    categories: List<Category>,
    pagerState: PagerState,
    getItemCountForCategory: (Category) -> Int?,
    onTabItemClick: (Int) -> Unit,
    onLongClickCategory: (Category) -> Unit,
) {
    val current = pagerState.currentPage.coerceAtMost(categories.lastIndex)
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem(current.coerceAtLeast(0))
    }
    Column(
        modifier = Modifier
            .zIndex(2f)
            .eggikuTutorialTarget(EggikuTutorial.LIBRARY_PILLS),
    ) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(categories, key = { _, it -> it.id }) { index, category ->
                val selected = index == current
                val color by animateColorAsState(
                    if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    },
                    label = "inkTab",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .combinedClickable(
                            onClick = { onTabItemClick(index) },
                            onLongClick = { onLongClickCategory(category) },
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (EggikuCategoryLock.isHidden(category.id)) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(12.dp),
                            )
                        }
                        Text(
                            text = category.visualName.uppercase(Locale.getDefault()),
                            style = eggikuInkLabel(MaterialTheme.typography.labelMedium),
                            color = color,
                            maxLines = 1,
                        )
                        getItemCountForCategory(category)?.let { count ->
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = color.copy(alpha = 0.6f),
                                modifier = Modifier.padding(start = 5.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .width(18.dp)
                            .height(1.5.dp)
                            .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent),
                    )
                }
            }
        }
        EggikuHairline()
    }
}

/** Aurora GUIs: the categories as one segmented glass control */
@Composable
internal fun EggikuSegmentedCategories(
    categories: List<Category>,
    pagerState: PagerState,
    getItemCountForCategory: (Category) -> Int?,
    onTabItemClick: (Int) -> Unit,
    onLongClickCategory: (Category) -> Unit,
) {
    val current = pagerState.currentPage.coerceAtMost(categories.lastIndex)
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem(current.coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .zIndex(2f)
            .eggikuTutorialTarget(EggikuTutorial.LIBRARY_PILLS)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .glass(shape = CircleShape),
    ) {
        itemsIndexed(categories, key = { _, it -> it.id }) { index, category ->
            val selected = index == current
            val container by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                label = "segment",
            )
            val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(container)
                    .combinedClickable(
                        onClick = { onTabItemClick(index) },
                        onLongClick = { onLongClickCategory(category) },
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                if (EggikuCategoryLock.isHidden(category.id)) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .size(14.dp),
                    )
                }
                Text(
                    text = category.visualName,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    maxLines = 1,
                )
                getItemCountForCategory(category)?.let { count ->
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = content.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

/**
 * Islands and Aurora: the series you were last reading as one big "pick up where you left off" card.
 * Tap resumes it, press and hold opens it. Aurora's glows in the cover's own colour.
 */
@Composable
internal fun EggikuPickUpCard(
    item: LibraryItem,
    aurora: Boolean,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val manga = item.libraryManga.manga
    val cover = MangaCoverModel(
        mangaId = manga.id,
        sourceId = manga.source,
        isMangaFavorite = manga.favorite,
        ogUrl = manga.thumbnailUrl,
        lastModified = manga.coverLastModified,
    )
    val glow = cover.vibrantCoverColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(LocalEggikuCorners.current.card + 6.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .then(
                if (aurora) {
                    Modifier.glass(shape = shape)
                } else {
                    Modifier
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                },
            )
            .drawBehind {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(glow.copy(alpha = if (aurora) 0.35f else 0.22f), Color.Transparent),
                    ),
                )
            }
            .combinedClickable(onClick = onResume, onLongClick = onOpen)
            .padding(12.dp),
    ) {
        MangaCover.Book(
            data = cover,
            contentDescription = manga.title,
            modifier = Modifier
                .width(if (aurora) 108.dp else 84.dp)
                .clip(MaterialTheme.shapes.medium),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            Text(
                text = stringResource(KMR.strings.gui_pick_up_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = manga.title,
                style = if (aurora) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                text = stringResource(KMR.strings.continue_reading_unread, item.libraryManga.unreadCount.toInt()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
            Button(
                onClick = onResume,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(KMR.strings.gui_gallery_resume), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

/**
 * Midnight Ink's list: numbered editorial rows with thin lines between them. Ink Glass puts each row
 * in a dark glass card instead of the lines.
 */
@Composable
internal fun EggikuInkListRow(
    number: Int,
    item: LibraryItem,
    glassCard: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickContinueReading: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val manga = item.libraryManga.manga
    Column(modifier = if (glassCard) modifier.eggikuListCard() else modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .selectedBackground(isSelected)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = String.format(Locale.getDefault(), "%02d", number),
                // headlineSmall is serif in the Ink GUIs
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.width(52.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = manga.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    DownloadsBadge(count = item.downloadCount)
                    UnreadBadge(count = item.unreadCount)
                    EggikuTagBadges(mangaId = item.libraryManga.id)
                }
            }
            if (onClickContinueReading != null) {
                IconButton(onClick = onClickContinueReading) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(MR.strings.action_resume),
                    )
                }
            }
        }
        if (!glassCard) {
            EggikuHairline(modifier = Modifier.padding(horizontal = 20.dp))
        }
    }
}
// KMK <--

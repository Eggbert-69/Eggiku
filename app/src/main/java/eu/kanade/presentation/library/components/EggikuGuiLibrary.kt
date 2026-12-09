package eu.kanade.presentation.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.eggikuInkLabel
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel

// KMK -->

private fun LibraryManga.coverModel(): MangaCoverModel = MangaCoverModel(
    mangaId = manga.id,
    sourceId = manga.source,
    isMangaFavorite = manga.favorite,
    ogUrl = manga.thumbnailUrl,
    lastModified = manga.coverLastModified,
)

/** The cover's own color, or the theme's accent while it isn't known yet */
@Composable
private fun LibraryManga.glowColor(): Color =
    coverModel().vibrantCoverColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

private val LibraryManga.progress: Float
    get() = if (totalChapters > 0) (readCount.toFloat() / totalChapters).coerceIn(0f, 1f) else 0f

/** Which of the continue-reading series is shown, kept while you scroll */
@Composable
private fun rememberPicked(items: List<LibraryItem>): Pair<LibraryItem, (Long) -> Unit> {
    var pickedId by rememberSaveable { mutableLongStateOf(items.first().libraryManga.id) }
    val current = items.firstOrNull { it.libraryManga.id == pickedId } ?: items.first()
    return current to { id: Long -> pickedId = id }
}

/** Dots under a card that switch between the series you're reading */
@Composable
private fun PickerDots(
    items: List<LibraryItem>,
    current: LibraryItem,
    onPick: (Long) -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (items.size < 2) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        items.take(6).forEach { item ->
            val on = item.libraryManga.id == current.libraryManga.id
            val dot by animateColorAsState(if (on) color else color.copy(alpha = 0.3f), label = "pickDot")
            Box(
                modifier = Modifier
                    .size(width = if (on) 20.dp else 8.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(dot)
                    .clickable(role = Role.Tab) { onPick(item.libraryManga.id) },
            )
        }
    }
}

/**
 * Floating Islands: one big glass card for the series you're reading, with its progress and a Resume
 * button. Dots switch to the others you've got going.
 */
@Composable
fun IslandsPickUpCard(
    items: List<LibraryItem>,
    onResume: (LibraryManga) -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val (current, pick) = rememberPicked(items)
    val manga = current.libraryManga
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .glass(shape = RoundedCornerShape(28.dp))
                .combinedClickable(onClick = { onResume(manga) }, onLongClick = { onOpen(manga.id) })
                .padding(14.dp),
        ) {
            MangaCover.Book(
                data = manga.coverModel(),
                contentDescription = manga.manga.title,
                modifier = Modifier
                    .width(92.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .weight(1f)
                    .height(132.dp),
            ) {
                Column {
                    Text(
                        text = stringResource(KMR.strings.gui_pick_up),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = colors.primary,
                    )
                    Text(
                        text = manga.manga.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = stringResource(
                            KMR.strings.gui_chapters_left,
                            manga.readCount.toInt(),
                            manga.unreadCount.toInt(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Column {
                    ProgressBar(manga.progress, colors.primary, colors.onSurface.copy(alpha = 0.12f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .clickable { onResume(manga) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(KMR.strings.gui_resume),
                            color = colors.onPrimary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
        PickerDots(
            items = items,
            current = current,
            onPick = pick,
            color = colors.onSurface,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 10.dp),
        )
    }
}

@Composable
private fun ProgressBar(progress: Float, color: Color, track: Color, height: Int = 6) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(CircleShape)
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(height.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/**
 * Midnight Ink: the series you're reading as a magazine lead story. A big serif title, an italic line
 * on where you are, and the cover on the right. The others are listed underneath.
 */
@Composable
fun InkLede(
    items: List<LibraryItem>,
    onResume: (LibraryManga) -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val (current, pick) = rememberPicked(items)
    val manga = current.libraryManga
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
        HorizontalDivider(thickness = 1.dp, color = colors.onBackground)
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = { onResume(manga) }, onLongClick = { onOpen(manga.id) })
                .padding(vertical = 18.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(KMR.strings.gui_continue_reading).uppercase(),
                    style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                    color = colors.primary,
                )
                Text(
                    text = manga.manga.title,
                    fontFamily = FontFamily.Serif,
                    fontSize = 34.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-1).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = stringResource(
                        KMR.strings.gui_ink_lede_line,
                        manga.readCount.toInt(),
                        manga.unreadCount.toInt(),
                    ),
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = stringResource(KMR.strings.gui_resume) + "  →",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            MangaCover.Book(
                data = manga.coverModel(),
                contentDescription = manga.manga.title,
                modifier = Modifier.width(86.dp),
            )
        }
        val others = items.filter { it.libraryManga.id != manga.id }.take(4)
        if (others.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = stringResource(KMR.strings.gui_also_reading).uppercase(),
                    style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                    color = colors.onSurfaceVariant,
                )
                others.forEach { item ->
                    Text(
                        text = item.libraryManga.manga.title,
                        fontFamily = FontFamily.Serif,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        modifier = Modifier.clickable { pick(item.libraryManga.id) },
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.onBackground.copy(alpha = 0.16f))
    }
}

/** Midnight Ink: categories as plain words with their counts, underlined when picked */
@Composable
fun InkCategoryTabs(
    categories: List<Category>,
    pagerState: PagerState,
    getItemCountForCategory: (Category) -> Int?,
    onTabItemClick: (Int) -> Unit,
    onLongClickCategory: (Category) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 10.dp),
    ) {
        categories.forEachIndexed { index, category ->
            val selected = pagerState.currentPage == index
            Column(
                modifier = Modifier.combinedClickable(
                    role = Role.Tab,
                    onClick = { onTabItemClick(index) },
                    onLongClick = { onLongClickCategory(category) },
                ),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = category.visualName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) colors.onBackground else colors.onSurfaceVariant,
                    )
                    getItemCountForCategory(category)?.let {
                        Text(
                            text = " $it",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(if (selected) colors.onBackground else Color.Transparent),
                )
            }
        }
    }
}

/**
 * Midnight Ink: a numbered library row. The number, the title in serif, where you are, and how many
 * new chapters, all on thin lines and no covers.
 */
@Composable
fun InkListRow(
    number: Int,
    item: LibraryItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickContinueReading: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val manga = item.libraryManga
    val unread = if (item.unreadCount >= 0) item.unreadCount else manga.unreadCount
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isSelected) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 22.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(vertical = 13.dp),
        ) {
            Text(
                text = number.toString().padStart(2, '0'),
                fontFamily = FontFamily.Serif,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.width(26.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = manga.manga.title,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(KMR.strings.gui_read_of, manga.readCount.toInt(), manga.totalChapters.toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (unread > 0) {
                Text(
                    text = stringResource(KMR.strings.gui_new_count, unread.toInt()).uppercase(),
                    style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                    color = colors.primary,
                    modifier = if (onClickContinueReading != null) {
                        Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onClickContinueReading)
                            .padding(8.dp)
                    } else {
                        Modifier
                    },
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.onBackground.copy(alpha = 0.16f))
    }
}

/**
 * Aurora: a big panel in the cover's own color for what you're reading, with the cover, title and
 * Resume. Dots switch between the series you've got going.
 */
@Composable
fun AuroraHero(
    items: List<LibraryItem>,
    onResume: (LibraryManga) -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val (current, pick) = rememberPicked(items)
    val manga = current.libraryManga
    val colors = MaterialTheme.colorScheme
    val glow by animateColorAsState(manga.glowColor(), label = "heroColor")
    // Text sits on the cover color, so it's white or black depending on how light that is
    val onGlow = if (glow.luminance() > 0.55f) Color.Black else Color.White
    Column(modifier = modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(Brush.verticalGradient(listOf(glow, glow.copy(alpha = 0.55f))))
                .combinedClickable(onClick = { onResume(manga) }, onLongClick = { onOpen(manga.id) })
                .padding(18.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                MangaCover.Book(
                    data = manga.coverModel(),
                    contentDescription = manga.manga.title,
                    modifier = Modifier
                        .width(124.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(KMR.strings.gui_continue_reading).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = onGlow.copy(alpha = 0.85f),
                    )
                    Text(
                        text = manga.manga.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = onGlow,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = stringResource(
                            KMR.strings.gui_chapters_left,
                            manga.readCount.toInt(),
                            manga.unreadCount.toInt(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = onGlow.copy(alpha = 0.85f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .clip(CircleShape)
                            .background(colors.onBackground)
                            .clickable { onResume(manga) }
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = colors.background,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(KMR.strings.gui_resume),
                            color = colors.background,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
        PickerDots(
            items = items,
            current = current,
            onPick = pick,
            color = colors.onBackground,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 12.dp),
        )
    }
}

/**
 * Aurora: every category as a shelf of covers you swipe through sideways, streaming-app style. "See
 * all" opens that category as the usual grid.
 */
@Composable
fun AuroraShelves(
    categories: List<Category>,
    getItemsForCategory: (Category) -> List<LibraryItem>,
    getItemCountForCategory: (Category) -> Int?,
    selection: Set<Long>,
    onClick: (Category, LibraryManga) -> Unit,
    onLongClick: (Category, LibraryManga) -> Unit,
    onSeeAll: (Int) -> Unit,
    contentPadding: PaddingValues,
    header: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        contentPadding = contentPadding,
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "aurora-hero") { header() }
        categories.forEachIndexed { index, category ->
            val shelfItems = getItemsForCategory(category)
            if (shelfItems.isEmpty()) return@forEachIndexed
            item(key = "shelf-head-${category.id}") {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 18.dp, bottom = 8.dp),
                ) {
                    Text(
                        text = category.visualName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "  ·  " + (getItemCountForCategory(category) ?: shelfItems.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(KMR.strings.gui_see_all),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSeeAll(index) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            item(key = "shelf-${category.id}") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items = shelfItems, key = { "shelf-${category.id}-${it.id}" }) { item ->
                        AuroraShelfCover(
                            item = item,
                            selected = item.libraryManga.id in selection,
                            onClick = { onClick(category, item.libraryManga) },
                            onLongClick = { onLongClick(category, item.libraryManga) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuroraShelfCover(
    item: LibraryItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val manga = item.libraryManga
    val colors = MaterialTheme.colorScheme
    val unread = if (item.unreadCount >= 0) item.unreadCount else manga.unreadCount
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box {
            MangaCover.Book(
                data = manga.coverModel(),
                contentDescription = manga.manga.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .then(
                        if (selected) {
                            Modifier.border(3.dp, colors.primary, RoundedCornerShape(16.dp))
                        } else {
                            Modifier
                        },
                    ),
            )
            if (unread > 0) {
                Text(
                    text = unread.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.background,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(colors.onBackground)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = manga.manga.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(top = 6.dp, bottom = 2.dp)
                .graphicsLayer { alpha = if (selected) 0.7f else 1f },
        )
    }
}
// KMK <--

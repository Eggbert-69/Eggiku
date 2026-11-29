package eu.kanade.presentation.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.eggikuSlideHovered
import eu.kanade.presentation.components.eggikuSlideTarget
import eu.kanade.presentation.components.eggikuSlideTrigger
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

private val categoryPalette = listOf(
    0xFFF2C38E,
    0xFF6DBE5A,
    0xFF7FA8E8,
    0xFF9C7BFF,
    0xFFF48FB1,
    0xFF2FB5C9,
    0xFFD8453B,
    0xFFFFD54F,
)

/** A steady colour for each category, so its dot looks the same everywhere */
fun eggikuCategoryColor(category: Category): Color =
    Color(categoryPalette[(category.id.hashCode() and 0x7fffffff) % categoryPalette.size])

/**
 * Category tabs as colour pills. Tap one to switch, or hold one and slide along the row to the
 * category you want, and let go.
 */
@Composable
internal fun EggikuCategoryPills(
    categories: List<Category>,
    pagerState: PagerState,
    getItemCountForCategory: (Category) -> Int?,
    onTabItemClick: (Int) -> Unit,
) {
    val current = pagerState.currentPage.coerceAtMost(categories.lastIndex)
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem(current.coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.zIndex(2f),
    ) {
        itemsIndexed(categories, key = { _, it -> it.id }) { index, category ->
            val key = "category-pill-${category.id}"
            val selected = index == current
            val hovered = eggikuSlideHovered(key)
            val container by animateColorAsState(
                when {
                    hovered -> MaterialTheme.colorScheme.secondaryContainer
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "pill",
            )
            val content = if (selected && !hovered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(container)
                    .then(if (hovered) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                    .eggikuSlideTarget(key) { onTabItemClick(index) }
                    .eggikuSlideTrigger(holdOnly = true, onOpen = { onTabItemClick(index) }, onCancel = {})
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (EggikuCategoryLock.isHidden(category.id)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(eggikuCategoryColor(category)),
                    )
                }
                Text(
                    text = category.visualName,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 7.dp),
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

/** Categories as a grid of shelves: three covers, how many series, and new chapters */
@Composable
internal fun EggikuShelfGrid(
    categories: List<Category>,
    getItemsForCategory: (Category) -> List<LibraryItem>,
    contentPadding: PaddingValues,
    onOpen: (Int) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 12.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(categories, key = { _, it -> it.id }) { index, category ->
            val items = getItemsForCategory(category)
            val withNew = items.count { it.unreadCount > 0 }
            Surface(
                onClick = { onOpen(index) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) { slot ->
                            val item = items.getOrNull(slot)
                            Box(modifier = Modifier.weight(1f)) {
                                if (item != null && !EggikuCategoryLock.isHidden(category.id)) {
                                    MangaCover.Book(
                                        data = item.libraryManga.manga.asMangaCover(),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    MangaCover.Book(
                                        data = null,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        bgColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (EggikuCategoryLock.isHidden(category.id)) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(eggikuCategoryColor(category)),
                            )
                        }
                        Text(
                            text = category.visualName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 7.dp),
                        )
                        if (withNew > 0) {
                            Text(
                                text = withNew.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(KMR.strings.library_shelves_series, items.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
// KMK <--

package eu.kanade.presentation.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.kanade.presentation.category.visualName
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import tachiyomi.domain.category.model.Category
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.LocalEggikuEffect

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
    EggikuCategoryColors.colorOf(category.id)
        ?: Color(categoryPalette[(category.id.hashCode() and 0x7fffffff) % categoryPalette.size])

/** The same idea for a tag, by its name */
internal fun eggikuTagColor(tag: String): Color =
    Color(categoryPalette[(tag.lowercase().hashCode() and 0x7fffffff) % categoryPalette.size])

/** Category tabs as colour pills. Tap one to switch; hold one to change its colour */
@Composable
internal fun EggikuCategoryPills(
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
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .zIndex(2f)
            .eggikuTutorialTarget(EggikuTutorial.LIBRARY_PILLS),
    ) {
        itemsIndexed(categories, key = { _, it -> it.id }) { index, category ->
            val selected = index == current
            val container by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                label = "pill",
            )
            val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            // Egg Carton: pills shaped like carton cups (flat top, round bottom)
            val pillShape = if (LocalEggikuEffect.current == EggikuEffect.EGG_CARTON) CartonCupShape else CircleShape
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(container)
                    .combinedClickable(
                        onClick = { onTabItemClick(index) },
                        onLongClick = { onLongClickCategory(category) },
                    )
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

// KMK <--

// KMK -->
private val CartonCupShape = RoundedCornerShape(
    topStartPercent = 18,
    topEndPercent = 18,
    bottomEndPercent = 50,
    bottomStartPercent = 50,
)
// KMK <--
